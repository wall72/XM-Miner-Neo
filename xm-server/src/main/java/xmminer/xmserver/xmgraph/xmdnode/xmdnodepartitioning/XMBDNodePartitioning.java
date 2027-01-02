package xmminer.xmserver.xmgraph.xmdnode.xmdnodepartitioning;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.BitSet;
import java.util.Random;

import xmminer.xmserver.xmgraph.arcfile.ArcFiles;
import xmminer.xmserver.xmgraph.arcfile.ArcRowSelection;
import xmminer.xmserver.xmgraph.xmdnode.xmdatamanage.*;

public class XMBDNodePartitioning
{
  // ArcRowSelection의 출력 번호입니다.
  private static final int TRAINING = 0;
  private static final int VALIDATION = 1;

  private String current_name = "XMDNodePartitioning";
  private String project;
  private String p_arc;
  private String t_arc;
  private String v_arc;
  private String job;   
  private int[][] training_value_array;
  private int[][] validation_value_array;
  private CXMPartitioning cp = new CXMPartitioning();
  private CXMPartitioningMetaDataManager cdm;
  private CXMPartitioningRunMetaDataReader crr;
  private int total_rows;
  private int partition_index;  
  private int selected_index;
  private int training_number_value;
  private int validation_number_value;
  private int m_pbMin;
  private int m_pbMax;
  // 실행하는 동안 다른 스레드가 읽고 중지합니다.
  private volatile int m_pbValue;
  private volatile boolean m_bStop;
  private volatile boolean m_bAlive;
  // 테스트가 정해진 난수로 바꿉니다.
  private Random rand = new Random();
// Modified by Sun Jee Hun ///////////////////////////////////////////////////////
	private String[] column_list;
//////////////////////////////////////////////////////////////////////////////////

  public XMBDNodePartitioning () 
  {
    super();
//	init();
  }
  
  public int setFileStatus (java.lang.String project_name, 
                            java.lang.String previous_arc, 
                            java.lang.String training_arc, 
                            java.lang.String validation_arc, 
                            java.lang.String job_status) 
 {
    project = project_name;
    p_arc = previous_arc;
    t_arc = training_arc;
    v_arc = validation_arc;
    job = job_status;

	if (job_status.equals("edit"))
    {
         cdm = new CXMPartitioningMetaDataManager();     
         int r = cdm.setMetaData(project,p_arc,t_arc,v_arc,current_name); 

		 if (r!=0)
         {
             return(1);
         }    
         total_rows = cdm.getTotalRows();       
		 
		 // Modified by Sun Jee Hun ///////////////////////////////////////////////////////
		 column_list = cdm.getColumnList();
		 //////////////////////////////////////////////////////////////////////////////////

         cp.setTotalRows(total_rows);                    
    }
    else if (job_status.equals("run"))
    {
        crr = new CXMPartitioningRunMetaDataReader();
        int r = crr.setMetaData(project,p_arc,t_arc,v_arc,current_name);
        if (r!=0)
        {
            return(1);
        }    

		total_rows = crr.getTotalRows();   // crr = new CXMPartitioningRunMetaDataReader();
		
		// Modified by Sun Jee Hun ///////////////////////////////////////////////////////
		column_list = crr.getColumnList();
		//////////////////////////////////////////////////////////////////////////////////

		training_number_value = crr.getTrainingNumber();
        validation_number_value = crr.getValidationNumber();
        partition_index = crr.getPartitionIndex();
        if (partition_index==1)
        {
            training_value_array = crr.getTrainingValue();
            validation_value_array = crr.getValidationValue();    
        }
        cp.setTotalRows(total_rows);
    }
    return (0);
  }
    
// Modified by Sun Jee Hun ///////////////////////////////////////////////////////
	public java.lang.String[] getColumnList()
	{
		return column_list;
	}
//////////////////////////////////////////////////////////////////////////////////
  public void close()
  {
  	cdm.close();
  }

  public int calNumToPer (int i_int) 
  {
    return cp.calNumToPer(i_int);
  }

  public int calPerToNum (int i_int) 
  {
    return cp.calPerToNum(i_int);
  }

  public int getTotalRows () 
  {     
     return cp.getTotalRows();
  }  
  
  public void setSequentialPartitioningNumber(String[][] training_number, String[][] validation_number)
  {
      cdm.setTrainingValue(training_number);
      cdm.setValidationValue(validation_number);
  }  
  
  public void setSelectedIndex (int i_index) 
  {
      selected_index = i_index;
      cdm.setSelectedIndex(selected_index);
  }
  
  public void setTrainingNumber (int training_number) 
  {
       training_number_value = training_number;
       cdm.setTrainingNumber(training_number);  
  }

  public void setValidationNumber (int validation_number) 
  {
      validation_number_value = validation_number;  
      cdm.setValidationNumber(validation_number);
  }
  
  public void setTrainingValue (java.lang.String[][] training_value) 
  {   
      cdm.setTrainingValue(training_value);  
  }

  public void setValidationValue (java.lang.String[][] validation_value) 
  {     
      cdm.setValidationValue(validation_value);  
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
     m_pbMax = training_number_value + validation_number_value;
  }

  public int GetPBValue () 
  {    
      return m_pbValue;
  }  

  public int PerformRunning()
  {
      // 입력을 읽지 못하거나 출력을 쓰지 못하면 예외로 끝나고, 두 출력 모두 이전 결과가 남습니다. 중지한 실행도 이전
      // 결과를 바꾸지 않습니다.
      // @cc:careful 여기서 예외를 잡아 0을 돌려주면 실패한 분할이 성공으로 보입니다.
      try (ArcRowSelection selected = new ArcFiles(project).selectRows(p_arc, total_rows, t_arc, v_arc))
      {
          if (partition_index==0)
          {
              randomPartition(selected);
          }
          else if (partition_index==1)
          {
              orderedPartition(selected);
          }
          if (KeepRunning())
          {
              selected.commit(training_number_value, validation_number_value);
          }
      }
      catch (IOException e)
      {
          throw new UncheckedIOException(e);
      }
      return(0);
  }

  // 아직 고르지 않은 행을 무작위로 골라 훈련을 채우고, 이어서 검증을 채웁니다.
  private void randomPartition(ArcRowSelection selected) throws IOException
  {
      // 합이 전체보다 크면 고를 행이 없어 끝나지 않습니다.
      if (training_number_value < 0 || validation_number_value < 0
              || (long) training_number_value + validation_number_value > total_rows)
      {
          throw new IllegalStateException("partitioning");
      }
      BitSet used = new BitSet();
      for (int x = 1; KeepRunning() && x <= training_number_value + validation_number_value;)
      {
          m_pbValue = x;
          int rand_number = rand.nextInt(total_rows)+1;
          if (!used.get(rand_number))
          {
              used.set(rand_number);
              selected.add(x <= training_number_value ? TRAINING : VALIDATION, rand_number);
              x++;
          }
      }
  }

  private void orderedPartition(ArcRowSelection selected) throws IOException
  {
      int init_num;
      int end_num;
      int x = 1;
      for (int t=0; t<training_value_array.length; t++)
      {
           init_num = training_value_array[t][0];
           end_num = training_value_array[t][1];
           for (int u=init_num; KeepRunning() && u<=end_num; u++)
           {
                m_pbValue = x;
                selected.add(TRAINING, u);
                x++;                
           }
      }
      for (int v=0; v<validation_value_array.length;v++)
      {
           init_num = validation_value_array[v][0];
           end_num = validation_value_array[v][1];
           for (int w=init_num; KeepRunning() && w<=end_num; w++)
           {
                m_pbValue = x;
                selected.add(VALIDATION, w);
                x++;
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
//    String name = "XMBDNodePartitioning";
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