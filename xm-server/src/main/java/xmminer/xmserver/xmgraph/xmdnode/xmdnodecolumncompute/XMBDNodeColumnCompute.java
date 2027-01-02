package xmminer.xmserver.xmgraph.xmdnode.xmdnodecolumncompute;

import xmminer.xmapi.ComputeCheckValue;
import xmminer.xmlib.xmtable.CXMTableSaver;

// Column Compute 데이터 노드의 서버 객체(SPEC-20270102-column-compute REQ-2~REQ-8). 아직 구현이 없는 틀입니다.
public class XMBDNodeColumnCompute
{
  public static final int OK = 0;
  public static final int FAILED = 1;
  public static final int CHANGED = 2;
  public static final int STOPPED = 3;

  static final int MAX_ROW_BYTES = 16383;

  public int setFileStatus (String project_name, String previous_arc, String next_arc, String job_status)
  {
    return OK;
  }

  public String[] getColumnList ()
  {
    return new String[0];
  }

  public String[] getColumnType ()
  {
    return new String[0];
  }

  public String getComputeName ()
  {
    return "";
  }

  public String getComputeFormula ()
  {
    return "";
  }

  public ComputeCheckValue check (String name, String formula)
  {
    return new ComputeCheckValue("", 0);
  }

  public int saveSettings (String name, String formula)
  {
    return OK;
  }

  CXMTableSaver newSaver ()
  {
    return new CXMTableSaver();
  }

  public int GetPBMin ()
  {
    return 0;
  }

  public int GetPBMax ()
  {
    return 0;
  }

  public int GetPBValue ()
  {
    return 0;
  }

  public int InitializeRunning ()
  {
    return OK;
  }

  public int Run ()
  {
    return OK;
  }

  public boolean IsRunning ()
  {
    return false;
  }

  public void StopRunning ()
  {
  }
}
