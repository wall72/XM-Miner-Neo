
//Title:        XM-Miner
//Version:
//Copyright:    Copyright (c) 1999
//Author:       Yong Uk Song
//Company:      DIS
//Description:  XM-Miner

package xmminer.xmclient.xmlib;

import java.util.*;

// 차트 데이터 모델입니다. 행 0은 X 값, 행 1..getNumRows()-1은 Y 계열, 열은 점입니다.
// JCChart의 Chartable(ARRAY 해석)과 같은 모양이며, XMChartFactory가 이 모양을 읽습니다.
public interface XMChartable
{
  public abstract String GetChartType();
  public abstract Object getDataItem(int row, int column);
  public abstract Vector getRow(int row);
  public abstract int getNumRows();
  public abstract String[] getPointLabels();
  // row는 Y 계열의 0부터 센 번호입니다(행 row + 1).
  public abstract String getSeriesName(int row);
  public abstract String getSeriesLabel(int row);
  public abstract String getName();
}
