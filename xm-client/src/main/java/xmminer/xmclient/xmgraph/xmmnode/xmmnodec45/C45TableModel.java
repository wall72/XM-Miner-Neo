package xmminer.xmclient.xmgraph.xmmnode.xmmnodec45;

import javax.swing.table.AbstractTableModel;
import javax.swing.JCheckBox;
import java.util.Vector;
import xmminer.xmclient.XMText;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;


class C45TableModel extends AbstractTableModel
{
  private static final Logger logger = LoggerFactory.getLogger(C45TableModel.class);

  Object[][] i_data = new Object[630][6];  //(frolle)


  String[] cn = {XMText.get("mnode.col.number"), XMText.get("mnode.col.name"), XMText.get("mnode.col.dataType"),
      XMText.get("mnode.c45.col.input"), XMText.get("mnode.c45.col.output"), XMText.get("mnode.c45.col.notUsed")};
  int num_attributes = 0;   //DB의 Attributes 수(=talbe의 row 수)
  boolean m_bEnable=true;

  public int getColumnCount() { //4
    return cn.length;
  }

  public int getRowCount() {  //DB의 Attributes 수(=talbe의 row 수)
    //return i_data.length;
    return num_attributes;
  }

  public String getColumnName(int col) {
         return cn[col];
  }

  public Object getValueAt(int row, int col) {
         return i_data[row][col];
  }

  public Class getColumnClass(int c) {
        return getValueAt(0, c).getClass();
  }

  public void SetEnable(boolean m_aEnable)
  {
   m_bEnable=m_aEnable;
  }

  public boolean isCellEditable(int row, int col)
  {
    /*if (col >= 3)
    {
      System.out.println( "isCellEditable row="+ row+"   col"+col+"  m_bEnable"+m_bEnable);
      return m_bEnable; //checkbox
    }
    else*/
      return false;
  }

  public void setValueAt(Object value, int row, int col) {
          if(m_bEnable)
          {
                    i_data[row][col] = value;
                    fireTableCellUpdated(row, col);
           }         
  }
  public void setValueBool(int row, int col,int num_rows) {
          int i;
          for(i=3;i<=5;i++)
          {
            logger.debug("row= {}   col={}  i ={}", row, col, i);
			if(i==col)
			{
			    i_data[row][i] = new Boolean(true);
				logger.debug("row= {}   col={}  i ={}  true", row, col, i);
			}
            else 
			{
			    i_data[row][i] = new Boolean(false);
				logger.debug("row= {}   col={}  i ={}  false", row, col, i);
            }
			if(col==3 || col==4)
            fireTableCellUpdated(row, i);
          }
          
          
          if(col==4)
          {
            for(i=0;i<num_rows;i++)
            {
               
			  if(row!=i)
			  {
                boolean check=((Boolean)i_data[i][4]).booleanValue();
				if(check)
				     i_data[i][5] =new Boolean(true);
				i_data[i][4] = new Boolean(false);
				
			  }
				logger.debug("row= {}   col={}  i ={}  false", row, col, i);
			fireTableCellUpdated(i, col);
            }	
          }	  
          
  }

  public void setDataList(Object[][] value) {
            i_data = value;
  }

  public void setHeaderList(String[] val, Object[][] value) {
            cn = val;
            i_data = value;
  }

  //assoInputDialog의 생성자에서 불려지는 함수
  public void setData(Vector attriName, Vector attriType)
  {
    num_attributes = attriName.size(); //table의 row 수
    logger.debug("setData   #1");
	logger.debug("num_attributes={}", num_attributes);
	int i=0;
    for( i = 0; i < num_attributes-1;i ++)
    {
      //No. 넣기
      i_data[i][0] = new Integer( i + 1 );

      //attribute name cell 넣기
      i_data[i][1] = (String)attriName.elementAt(i);

      //attribute type cell 넣기
      i_data[i][2] = (String)attriType.elementAt(i);
      i_data[i][3] = new Boolean(true);
      i_data[i][4] = new Boolean(false);
      i_data[i][5] = new Boolean(false);
    }
    i_data[i][0] = new Integer( i + 1 );

      //attribute name cell 넣기
    i_data[i][1] = (String)attriName.elementAt(i);

      //attribute type cell 넣기
    i_data[i][2] = (String)attriType.elementAt(i);
    i_data[i][3] = new Boolean(false);
    i_data[i][4] = new Boolean(true);
    i_data[i][5] = new Boolean(false);

  }

//
//End of Class
//


}
