
/**
 * Title:        null<p>
 * Description:  null<p>
 * Copyright:    null<p>
 * Company:      <p>
 * @author
 * @version null
 */
package xmminer.xmlib.xmcompute;

import xmminer.xmlib.xmtable.*;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Vector;

public class CXMGetSequenceTransaction
{
  private CXMTableQuerier ctq = new CXMTableQuerier();
  private CXMGetUVRowNumber grn = new CXMGetUVRowNumber();
  private Vector seq_trans_v;
  private Comparable[] times;    // one per input row: BigDecimal for INTEGER and REAL columns, else String
  private String[] items;        // one per input row

  public CXMGetSequenceTransaction()
  {
  }

  /**
   * Reads and parses the time and item of every row. A numeric time that is not a number throws
   * NumberFormatException here, before any transaction is built.
   */
  public void setFileStatus(String project_name, String arc_name, String time_field, String trans_field, String target_field)
  {
      seq_trans_v = new Vector();

      CXMMetaDataReader mdr = new CXMMetaDataReader();
      mdr.setFileStatus(project_name, arc_name);
      int row_numbers = Integer.parseInt(mdr.getProfile("NUMBER_OF_ROWS"));
      String type = mdr.getProfiles(time_field)[0];
      mdr.close();
      boolean numeric = type.equals("REAL") || type.equals("INTEGER");

      ctq.setFileStatus(project_name, arc_name, null, new String[] {time_field, target_field});
      times = new Comparable[row_numbers];
      items = new String[row_numbers];
      for (int i=0; i<row_numbers; i++)
      {
          // the returned array is reused by the next read, so keep the values only
          String[] value = ctq.getStringArrayInColArray(i+1);
          times[i] = numeric ? (Comparable) new BigDecimal(value[0].trim()) : value[0];
          items[i] = value[1];
      }

      grn.setFileStatus(project_name,arc_name,trans_field);
  }

  public void close()
  {
      ctq.close();
  }

  /** One transaction per distinct time of the customer's rows, in time order; items keep the input row order. */
  public Vector getSequenceTransaction(byte[] position_array)
  {
      List<Integer> rows = getRowIndexPosition(position_array);
      // stable: rows with the same time stay in input order
      rows.sort((a, b) -> times[a-1].compareTo(times[b-1]));
      seq_trans_v.clear();
      Comparable time_value = null;
      String transaction_value = "";
      for (int row : rows)
      {
          if (time_value != null && times[row-1].compareTo(time_value) == 0)
          {
              transaction_value = transaction_value+","+items[row-1];
          }
          else
          {
              if (!transaction_value.equals(""))
              {
                 seq_trans_v.addElement(transaction_value);
              }
              transaction_value = items[row-1];
              time_value = times[row-1];
          }
      }
      if (!transaction_value.equals(""))
      {
          seq_trans_v.addElement(transaction_value);
      }
      return seq_trans_v;
  }

  /** The row numbers (from 1) of one customer, in input order. */
  private List<Integer> getRowIndexPosition(byte[] position_array)
  {
     List<Integer> rows = new ArrayList<Integer>();
     rows.add(grn.getRowNumber(position_array));
     int next_row_index;
     do
     {
         next_row_index = grn.getNextRowNumber();
         if (next_row_index > 0)
         {
            rows.add(next_row_index);
         }
     } while (next_row_index > 0);
     return rows;
  }

}
