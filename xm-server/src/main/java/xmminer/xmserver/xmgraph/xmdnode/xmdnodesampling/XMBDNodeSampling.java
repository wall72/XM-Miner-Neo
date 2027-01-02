/*--------------------------------------------------------------------------*/
//																			//
//		Title : XM-Miner 서버 샘플링 모듈									//
//	 	2001년 3월 16일 수정 시작 (by 선지헌)									//
//		2001년 3월 16일 현재 랜덤 샘플링과 클러스터 샘플링 구현되어있음		//
//		Last update : 2001년 3월 21일 선지헌									//
//			- 체계적 표본추출 완료 (3월 21일)									//
//																			//
/*--------------------------------------------------------------------------*/

package xmminer.xmserver.xmgraph.xmdnode.xmdnodesampling;

import java.io.*;
import xmminer.xmserver.xmgraph.arcfile.ArcFiles;
import xmminer.xmserver.xmgraph.arcfile.ArcRowSelection;
import xmminer.xmserver.xmgraph.xmdnode.xmdatamanage.*;
import java.util.BitSet;
import java.util.Random;


public class XMBDNodeSampling
{
  // sampling_index의 값(0은 무작위)과 cbox_idx의 값(1은 복원)입니다.
  private static final int CLUSTER = 1;
  private static final int SYSTEMATIC = 2;
  private static final int WITHOUT_REPLACEMENT = 0;

  private String current_name = "XMDNodeSampling";
  private String project;
  private String p_arc;
  private String n_arc;
  private String job;
  private CXMSampling cs = new CXMSampling();
  private CXMSamplingMetaDataManager cdm;
  private CXMSamplingRunMetaDataReader crr;

  // Modified by Sun Jee Hun --------------------------------------------------//
//  private CXMDataQueryMetaDataManager cdm2;
  // --------------------------------------------------------------------------//

  private int total_rows;
  private int sampling_number;
  private int sampling_index;
  private int cbox_idx;
  private int clustering_number;
  private int m_pbMin;
  private int m_pbMax;
  // 실행하는 동안 다른 스레드가 읽고 중지합니다.
  private volatile int m_pbValue;
  private volatile boolean m_bStop;
  private volatile boolean m_bAlive;
  private Random rand;
  // 이번 실행에서 고른 행입니다.
  private final BitSet used = new BitSet();

  //Modified by Sun Jee Hun ---------------------------------------------------//
  private String[] column_list;
  private String[] column_type;
  //---------------------------------------------------------------------------//

  public XMBDNodeSampling ()
  {
    super();
//	init();
  }

  public int setFileStatus (java.lang.String project_name, 
							java.lang.String previous_arc, 
							java.lang.String next_arc, 
							java.lang.String job_status)
  {
        project = project_name;
        p_arc = previous_arc;
        n_arc = next_arc;
        job = job_status;
        if (job.equals("edit"))
        {
            cdm = new CXMSamplingMetaDataManager();
            int r = cdm.setMetaData(project,p_arc,n_arc,current_name);
            if (r!=0)
            {
                return(1);
            }
            total_rows = cdm.getTotalRows();
			// Modified by Sun Jee Hun ---------------------------------------------//
			// 데이터로부터 컬럼정보를 읽어온다.
			column_list = cdm.getColumnList();
			// ---------------------------------------------------------------------//
            cs.setTotalRows(total_rows);
        }
        else if (job.equals("run"))
        {
            crr = new CXMSamplingRunMetaDataReader();
            int r = crr.setMetaData(project,p_arc,n_arc,current_name);
            if (r!=0)
            {
                return(1);
            }
            total_rows = crr.getTotalRows();
			column_list = crr.getColumnList();

            sampling_number = crr.getSamplingNumber();
            sampling_index = crr.getSelectedIndex();
            cbox_idx = crr.getCboxIndex();
            if (sampling_index==1)
            {
                clustering_number = crr.getClusteringNumber();
            }
            cs.setTotalRows(total_rows);
            rand = new Random();

        }
        return(0);
  }

  // 설정 창이 고친 설정을 저장합니다. 클라이언트는 실행 뒤에도 늘 부르는데, 프로젝트를 다시 연 뒤에는 실행만 한
  // 핸들이라 저장할 설정이 없습니다.
  public void close()
  {
  	if (cdm != null)
  	{
  		cdm.close();
  	}
  }

  public int calNumToPer (int i_int)
  {
    return cs.calNumToPer(i_int);
  }

// Modified by Sun Jee Hun ---------------------//
// 체계적 표본 추출에서 사용되는 K값의 계산(전체자료 / 샘플수)
  public int calKValue(int sampling_number)
  {
	return cs.calKValue(sampling_number);
  }

  public java.lang.String[] getColumnList()
  {
    return column_list;
  }
// ---------------------------------------------//

  public int calPerToNum (int i_int)
  {
    return cs.calPerToNum(i_int);
  }

  public int getTotalRows ()
  {
    return cs.getTotalRows();
  }

  public void setSamplingNumber (int i_int)
  {
    cdm.setNewRowNum(i_int);
  }

  public void setSelectedIndex (int i_int)
  {
    cdm.setSelectedIndex(i_int);
  }

  public void setCheckBoxValue (int i_int)
  {
    cdm.setCboxIndex(i_int);
  }

  public void setClusteringNumber (int i_int)
  {
    cdm.setClusteringNumber(i_int);
  }

   public int GetPBMin ()
  {
    SetPBMin();
    return m_pbMin;
  }

  private void SetPBMin ()
  {
    m_pbMin = 1;
  }

  public int GetPBMax ()
  {
    SetPBMax();
    return m_pbMax;
  }

  private void SetPBMax ()
  {
    m_pbMax = sampling_number;
  }

  public int GetPBValue ()
  {
    return m_pbValue;
  }

  // Modified by Sun Jee Hun-----------------------------//
  // 실제 행동하는 부분
  // 입력을 읽지 못하거나 출력을 쓰지 못하면 예외로 끝나고, 이전 결과가 남습니다. 중지한 실행도 이전 결과를 바꾸지 않습니다.
  // @cc:careful 여기서 예외를 잡아 0을 돌려주면 실패한 추출이 성공으로 보입니다.
  public int PerformRunning()
  {
	  if (!canSample(total_rows, sampling_number, sampling_index, cbox_idx, clustering_number))
	  {
		throw new IllegalStateException("sampling");
	  }
	  used.clear();
	  try (ArcRowSelection selected = new ArcFiles(project).selectRows(p_arc, total_rows, n_arc))
	  {
		switch (sampling_index)
		{
		  case 0:
			randomSampling(selected);
			break;

		  case CLUSTER:
			clusterSampling(selected);
			break;

		  case SYSTEMATIC:
			systematicSampling(selected);
			break;
		}
		if (KeepRunning())
		{
			selected.commit(sampling_number);
		}
	  }
	  catch (IOException e)
	  {
		throw new UncheckedIOException(e);
	  }
	  return (0);
  }

  // 이 설정으로 number개를 고를 수 있는지입니다. 고를 수 없는 설정은 0으로 나누거나, 고를 행이 없어 끝나지 않습니다.
  // 실행 전에는 DNodeRunPolicy가, 실행할 때는 PerformRunning이 봅니다.
  public static boolean canSample(int total, int number, int method, int replacement, int clusters)
  {
	  boolean without = replacement == WITHOUT_REPLACEMENT;
	  if (total < 1 || number < 1 || method < 0 || method > SYSTEMATIC)
	  {
		return false;
	  }
	  // 체계적 추출은 K = 전체 / 샘플 수가 1 이상이어야 합니다.
	  if ((without || method == SYSTEMATIC) && number > total)
	  {
		return false;
	  }
	  if (method != CLUSTER)
	  {
		return true;
	  }
	  if (clusters < 1 || clusters > total)
	  {
		return false;
	  }
	  // 비복원 군집 추출: 몫은 number / clusters(앞의 number % clusters개 군집은 1 더), 군집 크기는
	  // total / clusters(마지막 군집은 나머지 포함)입니다. 마지막 군집은 몫에 1이 더해지지 않고 크기가 가장 작지 않으므로,
	  // 가장 큰 몫(첫 군집)이 가장 작은 크기에 들어가면 모두 들어갑니다.
	  int largestShare = number / clusters + (number % clusters > 0 ? 1 : 0);
	  return !without || largestShare <= total / clusters;
  }
  // ----------------------------------------------------//

  // Modified by Sun Jee Hun-----------------------------//
  // 체계적 표본추출: 첫 번호는 1~K이고, K행마다 하나씩 sampling_number개입니다.
  private void systematicSampling(ArcRowSelection selected) throws IOException
  {
	int K = total_rows / sampling_number;
	int next_number = rand.nextInt(K) + 1;

	for (int x = 1; KeepRunning() && x <= sampling_number; x++)
	{
		m_pbValue = x;
		selected.add(0, next_number);
		next_number = next_number + K;
	}
  }
  // ----------------------------------------------------//


  // 랜덤 샘플링
  private void randomSampling(ArcRowSelection selected) throws IOException
  {
      for (int x = 1; KeepRunning() && x <= sampling_number;)
      {
          m_pbValue = x;
          int rand_number = rand.nextInt(total_rows)+1;
          if (isSelectable(rand_number))
          {
              selected.add(0, rand_number);
              x++;
          }
      }
  }

  // 비복원 추출에서는 이미 고른 행을 다시 고르지 않습니다.
  private boolean isSelectable(int rand_number)
  {
      if (cbox_idx==WITHOUT_REPLACEMENT && used.get(rand_number))
      {
          return false;
      }
      used.set(rand_number);
      return true;
  }

  // 군집 샘플링
  private void clusterSampling(ArcRowSelection selected) throws IOException
  {
      int rand_number = 0;
      int cluster_cnt = 1;
      int number_cnt = 0;
      int number_in_cluster = getNumberInCluster();
      int[] cluster_sampling_number = getSamplingNumberInCluster();

      if (cbox_idx==1)	// 복원 추출
      {
		 for (int x = 1; KeepRunning() && x <= sampling_number; )
         {
			 m_pbValue = x;

             if (number_cnt == cluster_sampling_number[cluster_cnt-1])
             {
				   cluster_cnt = cluster_cnt + 1;
                   number_cnt = 0;
             }else{}

             if (cluster_cnt==clustering_number)
             {
					rand_number = getRandNumber(number_in_cluster,cluster_cnt,true);
                    cluster_cnt = 1;
             }

             else
             {
                    rand_number = getRandNumber(number_in_cluster,cluster_cnt,false);
             }
             selected.add(0, rand_number);
             number_cnt = number_cnt + 1;
             x++;
         }
      }
      else if (cbox_idx==0)	// 비복원추출
      {
            for (int x = 1; KeepRunning() && x <= sampling_number;)
            {
                  m_pbValue = x;
                  if (number_cnt == cluster_sampling_number[cluster_cnt-1])
                  {
                        cluster_cnt = cluster_cnt + 1;
                        number_cnt = 0;
                  }
                  rand_number = getRandNumber(number_in_cluster,cluster_cnt,cluster_cnt==clustering_number);
                  if (isSelectable(rand_number))
                  {
                        selected.add(0, rand_number);
                        number_cnt = number_cnt + 1;
                        x++;
                  }
            }
      }
  }

  private int getNumberInCluster()
  {
      int quot = total_rows/clustering_number;
      return quot;
  }

  private int[] getSamplingNumberInCluster()
  {
      int[] result = new int[clustering_number];
      int quot = sampling_number/clustering_number;
      int mod = sampling_number%clustering_number;
      for (int i=0; i<clustering_number; i++)
      {
          if (mod>0)
          {
              result[i] = quot + 1;
              mod = mod - 1;
          }
          else
          {
              result[i] = quot;
          }
      }
      return result;
  }

  private int getModNumber()
  {
      int mod = total_rows%clustering_number;
      return mod;
  }

  private int getRandNumber(int number_in_cluster, int cluster_cnt, boolean last_cluster_check)
  {
        if (last_cluster_check)
        {
            return getNumberInLastCluster(number_in_cluster, cluster_cnt);
        }
        else
        {
            return getNumberInOtherCluster(number_in_cluster, cluster_cnt);
        }
  }

  private int getNumberInLastCluster(int number_in_cluster, int cluster_cnt)
  {
        int rand_number = rand.nextInt(total_rows)+1;
        if (cluster_cnt==1)
        {
              return rand_number;
        }
        else
        {
              int init_limit_number = number_in_cluster*(cluster_cnt-1);
              if (init_limit_number < rand_number)
              {
                  return rand_number;
              }
              else
              {
                  return getNumberInLastCluster(number_in_cluster, cluster_cnt);
              }
        }
  }

  private int getNumberInOtherCluster(int number_in_cluster, int cluster_cnt)
  {
        int limit_number = number_in_cluster*cluster_cnt;
        int rand_number = rand.nextInt(limit_number)+1;
        if (cluster_cnt==1)
        {
              if (rand_number<=limit_number)
              {
                  return rand_number;
              }
              else
              {
                  return getNumberInOtherCluster(number_in_cluster, cluster_cnt);
              }
        }
        else
        {
              int init_limit_number = number_in_cluster*(cluster_cnt-1);
              if ((init_limit_number < rand_number)&&(rand_number<= limit_number))
              {
                  return rand_number;
              }
              else
              {
                  return getNumberInOtherCluster(number_in_cluster, cluster_cnt);
              }
        }
  }

  public int Run ()
  {
    m_bStop = false;
    m_bAlive = true;
    try
    {
      return PerformRunning();
    }
    finally
    {
      m_bAlive = false;
      m_bStop = true;
    }
  }

  public boolean KeepRunning ()
  {
    return(!m_bStop);
  }

  public void StopRunning ()
  {
    m_bStop = true;
  }

  public boolean IsRunning ()
  {
    return(m_bAlive);
  }

//  public static ServerMonitorPage monitor = null;
//  private void init() {
//    java.util.ResourceBundle res = java.util.ResourceBundle.getBundle("xmminer.xmserver.ServerResources");
//    String name = "XMBDNodeSampling";
//    if (monitor == null) {
////    monitor = ServerMonitor.addPage(this, name);
////    monitor.showObjectCounter(true);
////	  monitor.showReadCounter(true);
////	  monitor.showWriteCounter(true);
//      ServerMonitor.register(name);
//    }
////    monitor.updateObjectCounter(1);
//    ServerMonitor.log(ServerResources.format(res.getString("created"), name));
//  }
}