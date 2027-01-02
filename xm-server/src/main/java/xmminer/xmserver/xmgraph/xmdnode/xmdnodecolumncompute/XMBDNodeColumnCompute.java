package xmminer.xmserver.xmgraph.xmdnode.xmdnodecolumncompute;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.NoSuchFileException;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;

import xmminer.xmapi.ComputeCheckValue;
import xmminer.xmapi.ComputeCodes;
import xmminer.xmlib.xmtable.CXMTableSaver;
import xmminer.xmserver.xmgraph.arcfile.ArcFiles;
import xmminer.xmserver.xmgraph.arcfile.ArcTable;
import xmminer.xmserver.xmgraph.arcfile.ArcTableReader;
import xmminer.xmserver.xmgraph.arcfile.ArcTableWriter;

// Column Compute 데이터 노드의 서버 객체(SPEC-20270102-column-compute REQ-2~REQ-8).
// 입력(previous_arc) 표의 모든 컬럼에 수식으로 계산한 REAL 컬럼 하나를 더한 일반 표를 출력(next_arc)으로 만듭니다.
// 파일을 읽고 바꾸는 일과 안전 검사는 ArcFiles가 합니다. 프로젝트·arc 이름은 호출자가 검사합니다.
public class XMBDNodeColumnCompute
{
  // setFileStatus, saveSettings, Run의 반환 값입니다.
  public static final int OK = 0;
  public static final int FAILED = 1;
  // 입력의 컬럼 이름이나 타입이 설정을 저장할 때와 다릅니다.
  public static final int CHANGED = 2;
  // 중지했습니다. 이전 결과는 그대로입니다.
  public static final int STOPPED = 3;

  static final int MAX_ROW_BYTES = ArcTableWriter.MAX_ROW_BYTES;
  // 새 컬럼 이름의 최대 글자 수입니다.
  private static final int MAX_NAME_LENGTH = 255;

  private static final String CURRENT_NAME = "XMDNodeColumnCompute";
  private static final String NAME_KEY = "compute_column_name";
  private static final String FORMULA_KEY = "compute_formula";
  private static final String NEW_PROPERTY =
      "REAL^INFINITE^CONTINUOUS^CARDINAL^not_sorted^not_filtered^not_transformed^computed";
  private static final List<String> NEW_KEYS = List.of("NEW_COLUMN_LIST", "NEW_COLUMN_INDEX", "NEW_DATA_FILE",
      "NEW_ROW_INDEX", "NUMBER_OF_NEW_COLUMNS");
  // arc 메타에 쓰이는 키입니다. 새 컬럼 이름도 같은 파일의 키가 되므로 이 이름은 받지 않습니다(D-11).
  private static final Set<String> RESERVED = Set.of("PREVIOUS_NODE", "NEXT_NODE", "DATA_FILE", "ROW_INDEX",
      "COLUMN_LIST", "OLD_COLUMN_LIST", "COLUMN_INDEX", "NUMBER_OF_COLUMNS", "NUMBER_OF_ROWS", "FILTERING_FILE",
      "NEW_COLUMN_LIST", "NEW_COLUMN_INDEX", "NEW_DATA_FILE", "NEW_ROW_INDEX", "NUMBER_OF_NEW_COLUMNS",
      "COLUMN_DELIMITER", "NULL_VALUE", "LEARNED_ARCNAME", "sampling_index", "sampling_select_option",
      "sampling_cluster_number", "partition_index", "ordered_training_number", "ordered_validation_number",
      NAME_KEY, FORMULA_KEY);

  // 이 노드가 저장한 설정과 그때의 입력 컬럼입니다.
  private record Settings (String name, String formula, ArcTable input)
  {
  }

  private String p_arc;
  private String n_arc;
  private ArcFiles arcs;
  private ArcTable input;
  private Settings saved;
  private ComputeFormula formula;
  private volatile int m_pbMax;
  private volatile int m_pbValue;
  private volatile boolean m_bStop;
  private volatile boolean m_bAlive;

  // 입력 컬럼과 저장한 설정을 읽기만 하고 아무것도 쓰지 않습니다. job_status가 run이면 실행할 수 있는지도 봅니다.
  public int setFileStatus (String project_name, String previous_arc, String next_arc, String job_status)
  {
    p_arc = previous_arc;
    n_arc = next_arc;
    arcs = new ArcFiles(project_name);
    input = null;
    saved = null;
    return read(job_status.equals("run"));
  }

  private int read (boolean run)
  {
    try
    {
      input = readInput();
      saved = readSettings();
      return run ? prepare() : OK;
    }
    catch (IOException | RuntimeException e)
    {
      return FAILED;
    }
  }

  private ArcTable readInput () throws IOException
  {
    return arcs.readInput(p_arc, n_arc, Set.of(NAME_KEY,FORMULA_KEY));
  }

  private int prepare ()
  {
    if (saved == null)
    {
      return FAILED;
    }
    if (!input.sameColumns(saved.input))
    {
      return CHANGED;
    }
    try
    {
      formula = ComputeFormula.parse(saved.formula, input.columns());
    }
    catch (ComputeFormula.FormulaException e)
    {
      return FAILED;
    }
    m_pbMax = Integer.parseInt(input.meta().get("NUMBER_OF_ROWS"));
    return m_pbMax < 0 ? FAILED : OK;
  }

  private Settings readSettings () throws IOException
  {
    Map<String, String> meta;
    try
    {
      meta = arcs.readMeta(n_arc);
    }
    catch (NoSuchFileException e)
    {
      return null;
    }
    String name = meta.get(NAME_KEY);
    String text = meta.get(FORMULA_KEY);
    if (!CURRENT_NAME.equals(meta.get("PREVIOUS_NODE")) || name == null || text == null)
    {
      return null;
    }
    ArcTable output = ArcTable.of(meta);
    int last = output.columns().length-1;
    if (!output.columns()[last].equals(name))
    {
      return null;
    }
    return new Settings(name, text,
        new ArcTable(meta, Arrays.copyOf(output.columns(),last), Arrays.copyOf(output.types(),last)));
  }

  public String[] getColumnList ()
  {
    return input == null ? null : input.columns();
  }

  public String[] getColumnType ()
  {
    return input == null ? null : input.types();
  }

  // 저장한 이름과 수식입니다. 아직 없으면 빈 문자열입니다.
  public String getComputeName ()
  {
    return saved == null ? "" : saved.name;
  }

  public String getComputeFormula ()
  {
    return saved == null ? "" : saved.formula;
  }

  // 이름을 먼저, 그다음 수식을 봅니다(REQ-3). setFileStatus가 입력을 읽은 뒤에 부릅니다.
  public ComputeCheckValue check (String name, String formula_text)
  {
    String code = checkName(name);
    if (!code.equals(ComputeCodes.OK))
    {
      return new ComputeCheckValue(code, ComputeCodes.NO_POSITION);
    }
    try
    {
      ComputeFormula.parse(formula_text, input.columns());
      return new ComputeCheckValue(ComputeCodes.OK, ComputeCodes.NO_POSITION);
    }
    catch (ComputeFormula.FormulaException e)
    {
      return new ComputeCheckValue(e.code, e.position);
    }
  }

  private String checkName (String name)
  {
    if (name == null || name.isBlank())
    {
      return ComputeCodes.NAME_EMPTY;
    }
    if (name.length() > MAX_NAME_LENGTH || !name.equals(name.strip()) || !Charset.defaultCharset().newEncoder().canEncode(name)
        || name.chars().anyMatch(c -> c == '[' || c == ']' || c == '^' || Character.isISOControl(c)))
    {
      return ComputeCodes.NAME_INVALID;
    }
    if (List.of(input.columns()).contains(name))
    {
      return ComputeCodes.NAME_DUPLICATE;
    }
    // 입력 메타에 있는 다른 키(예: 열거 값 목록인 <컬럼>_FILTERING_VALUE)도 덮어쓰지 않습니다.
    boolean legacy = List.of(ArcFiles.split(input.meta().get("NEW_COLUMN_LIST"))).contains(name);
    return RESERVED.contains(name) || (input.meta().containsKey(name) && !legacy) ? ComputeCodes.NAME_RESERVED
        : ComputeCodes.OK;
  }

  // 설정을 출력 메타에 저장합니다. 바뀐 것이 없으면 결과를 그대로 두고, 바뀌었으면 옛 결과를 지웁니다
  // (ArcFiles.saveSettings). 실패하면 이전 결과와 설정이 그대로입니다.
  public int saveSettings (String name, String formula_text)
  {
    try
    {
      if (input == null || !check(name,formula_text).code().equals(ComputeCodes.OK))
      {
        return FAILED;
      }
      ArcTable now = readInput();
      if (!now.sameColumns(input))
      {
        return FAILED;
      }
      input = now;
      saved = readSettings();
      boolean unchanged = saved != null && saved.name.equals(name) && saved.formula.equals(formula_text)
          && saved.input.sameColumns(now) && arcs.hasTable(n_arc);
      arcs.saveSettings(now, p_arc, n_arc, CURRENT_NAME, unchanged ? null : outputMeta(name,formula_text));
      saved = readSettings();
      return OK;
    }
    catch (IOException | RuntimeException e)
    {
      return FAILED;
    }
  }

  // 입력 메타를 물려받고(FILTERING_FILE 포함) 데이터 파일과 컬럼을 이 노드의 출력으로 바꿉니다.
  private Map<String, String> outputMeta (String name, String formula_text)
  {
    Map<String, String> meta = new LinkedHashMap<>(input.meta());
    meta.remove("NEXT_NODE");
    for (String column : ArcFiles.split(meta.get("NEW_COLUMN_LIST")))
    {
      if (!List.of(input.columns()).contains(column))
      {
        meta.remove(column);
      }
    }
    meta.keySet().removeAll(NEW_KEYS);
    int count = input.columns().length+1;
    meta.put("PREVIOUS_NODE", CURRENT_NAME);
    meta.put("DATA_FILE", n_arc);
    meta.put("ROW_INDEX", n_arc);
    meta.put("NUMBER_OF_COLUMNS", String.valueOf(count));
    meta.put("COLUMN_LIST", String.join("^",input.columns())+"^"+name);
    meta.put("COLUMN_INDEX", ArcFiles.columnIndex(count));
    for (String column : input.columns())
    {
      // 정렬·필터 표시는 입력 데이터 파일에 딸린 파일을 가리킵니다. 그대로 두면 C4.5가 없는 파일을 찾습니다.
      String[] property = ArcFiles.split(meta.get(column));
      if (property.length >= 6)
      {
        property[4] = "not_sorted";
        property[5] = "not_filtered";
        meta.put(column, String.join("^",property));
      }
    }
    meta.put(name, NEW_PROPERTY);
    meta.put(NAME_KEY, name);
    meta.put(FORMULA_KEY, formula_text);
    return meta;
  }

  public int GetPBMin ()
  {
    return 0;
  }

  public int GetPBMax ()
  {
    return m_pbMax;
  }

  // 계산한 행 수입니다.
  public int GetPBValue ()
  {
    return m_pbValue;
  }

  // 실행 요청을 받을 때 부릅니다. Run은 중지 표시를 지우지 않으므로, 요청 뒤 Run이 시작되기 전에 온 중지도 지킵니다.
  public int InitializeRunning ()
  {
    m_bStop = false;
    m_pbValue = 0;
    return OK;
  }

  // 메타를 다시 읽고 계산합니다. OK가 아니면 이전 결과는 그대로입니다(REQ-6, REQ-7).
  public int Run ()
  {
    m_bAlive = true;
    try
    {
      if (arcs == null)
      {
        return FAILED;
      }
      int ready = read(true);
      if (ready != OK)
      {
        return ready;
      }
      return arcs.writeTable(n_arc, newSaver(), input.columns().length+1, this::writeRows,
          outputMeta(saved.name,saved.formula), () -> m_bStop) ? OK : STOPPED;
    }
    catch (IOException | RuntimeException e)
    {
      return FAILED;
    }
    finally
    {
      m_bAlive = false;
    }
  }

  public boolean IsRunning ()
  {
    return m_bAlive;
  }

  public void StopRunning ()
  {
    m_bStop = true;
  }

  // 테스트가 쓰기 실패와 중지 시점을 만들 때 바꿉니다.
  CXMTableSaver newSaver ()
  {
    return new CXMTableSaver();
  }

  // 입력 셀의 바이트를 그대로 옮기고 계산한 값을 붙입니다. 중지했으면 false입니다.
  private boolean writeRows (ArcTableWriter writer) throws IOException
  {
    int count = input.columns().length;
    try (ArcTableReader reader = arcs.openReader(input, p_arc, m_pbMax, IntStream.range(0,count).toArray()))
    {
      for (int row=1; row<=m_pbMax; row++)
      {
        if (m_bStop)
        {
          return false;
        }
        byte[][] cells = Arrays.copyOf(reader.row(row), count+1);
        cells[count] = compute(cells);
        writer.row(cells);
        m_pbValue = row;
      }
    }
    return true;
  }

  // 한 행의 새 컬럼 값입니다. 계산할 수 없으면 빈 셀입니다.
  private byte[] compute (byte[][] cells)
  {
    String[] texts = new String[input.columns().length];
    for (int i=0; i<texts.length; i++)
    {
      if (formula.uses(i))
      {
        texts[i] = new String(cells[i]);
      }
    }
    double value = formula.evaluate(texts);
    return (Double.isNaN(value) ? "" : Double.toString(value)).getBytes();
  }
}
