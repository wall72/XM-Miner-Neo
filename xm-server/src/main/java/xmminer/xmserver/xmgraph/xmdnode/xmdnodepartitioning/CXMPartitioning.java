
//Title:        Data Manager
//Version:
//Copyright:    Copyright (c) 1999
//Author:       이승희
//Company:      대우정보시스템
//Description:  Your description
package xmminer.xmserver.xmgraph.xmdnode.xmdnodepartitioning;


public class CXMPartitioning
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

  public int calNumToPer(int i_num) //사용자가 입력한 행수를 백분율로 바꾸어 줌
  {
    float partitioning_percent = ((i_num*100)/total_rows);
    int rounded_partitioning_percent = java.lang.Math.round(partitioning_percent); //백분율을 반올림
    return rounded_partitioning_percent;
  }

  public int calPerToNum(int i_percent) //사용자가 입력한 백분율을 행수로 바꾸어 줌
  {
    float partitioning_number = (total_rows*i_percent)/100;
    int rounded_partitioning_number = java.lang.Math.round(partitioning_number); //열수를 반올림
    return rounded_partitioning_number;
  }
}
