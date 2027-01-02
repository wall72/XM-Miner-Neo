
//Title:        Data Manager
//Version:
//Copyright:    Copyright (c) 1999
//Author:       이승희
//Company:      대우정보시스템
//Description:  Your description
package xmminer.xmserver.xmgraph.xmdnode.xmdnodesampling;


public class CXMSampling //Sampling Class
{
  private int total_rows=0;

  public void setTotalRows(int i_num)
  {
    total_rows = i_num;
  }

  public int getTotalRows()
  {
    return total_rows;
  }

// Modified by Sun Jee Hun ---------------------//
// 체계적 표본 추출에서 사용되는 K값의 계산(전체자료 / 샘플수)
  public int calKValue(int sampling_number)
  {
	int K = total_rows / sampling_number;
	return K;
  }
// ---------------------------------------------//


  public int calNumToPer(int i_n) //사용자가 입력한 열수를 백분율로 바꾸어 줌
  {
    float s_p = ((i_n*100)/total_rows);
    int r_s_p = java.lang.Math.round(s_p); //백분율을 반올림
    return r_s_p;
  }

  public int calPerToNum(int i_p) //사용자가 입력한 백분율을 열수로 바꾸어 줌
  {
    float s_r = (total_rows*i_p)/100;
    int r_s_r = java.lang.Math.round(s_r); //열수를 반올림
    return r_s_r;
  }
}
