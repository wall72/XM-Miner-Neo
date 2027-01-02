package xmminer.xmserver.xmgraph.xmdnode.xmdnodecolumncompute;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.StringTokenizer;

import xmminer.xmapi.ComputeCheckValue;
import xmminer.xmapi.ComputeCodes;
import xmminer.xmlib.xmtable.CXMTableSaver;

// Column Compute 데이터 노드의 서버 객체(SPEC-20270102-column-compute REQ-2~REQ-8).
// 입력(previous_arc) 표의 모든 컬럼에 수식으로 계산한 REAL 컬럼 하나를 더한 일반 표를 출력(next_arc)으로 만듭니다.
// 메타는 다른 노드의 CXMMetaDataReader·CXMMetaDataSaver와 같은 형식과 문자 집합으로 읽고 쓰되, 임시 파일에 다 쓴 뒤
// 이름을 바꿉니다. 프로젝트·arc 이름은 호출자가 검사합니다.
public class XMBDNodeColumnCompute
{
  // setFileStatus, saveSettings, Run의 반환 값입니다.
  public static final int OK = 0;
  public static final int FAILED = 1;
  // 입력의 컬럼 이름이나 타입이 설정을 저장할 때와 다릅니다.
  public static final int CHANGED = 2;
  // 중지했습니다. 이전 결과는 그대로입니다.
  public static final int STOPPED = 3;

  // .cidx는 행 안의 위치를 128진수 두 자리로 적습니다.
  static final int MAX_ROW_BYTES = 128*128-1;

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

  // arc 하나의 메타와 일반 컬럼(COLUMN_LIST)입니다. 레거시 NEW_* 컬럼은 보지 않습니다(D-1).
  private record Table (Map<String, String> meta, String[] columns, String[] types)
  {
    boolean sameColumns (Table other)
    {
      return Arrays.equals(columns, other.columns) && Arrays.equals(types, other.types);
    }
  }

  // 이 노드가 저장한 설정과 그때의 입력 컬럼입니다.
  private record Settings (String name, String formula, Table input)
  {
  }

  private String project;
  private String p_arc;
  private String n_arc;
  private Path folder;
  private Table input;
  private Settings saved;
  private ComputeFormula formula;
  private volatile int m_pbMax;
  private volatile int m_pbValue;
  private volatile boolean m_bStop;
  private volatile boolean m_bAlive;

  // 입력 컬럼과 저장한 설정을 읽기만 하고 아무것도 쓰지 않습니다. job_status가 run이면 실행할 수 있는지도 봅니다.
  public int setFileStatus (String project_name, String previous_arc, String next_arc, String job_status)
  {
    project = project_name;
    p_arc = previous_arc;
    n_arc = next_arc;
    folder = Paths.get(System.getProperty("minerdir") + "/xmminer/user/", project_name);
    input = null;
    saved = null;
    if (p_arc.equals(n_arc))
    {
      return FAILED;
    }
    return read(job_status.equals("run"));
  }

  private int read (boolean run)
  {
    try
    {
      Table table = readInput();
      // 설정 키와 이름이 같은 컬럼은 출력 메타에서 설정과 구분할 수 없습니다.
      if (List.of(table.columns).contains(NAME_KEY) || List.of(table.columns).contains(FORMULA_KEY))
      {
        return FAILED;
      }
      input = table;
      saved = readSettings();
      return run ? prepare() : OK;
    }
    catch (IOException | RuntimeException e)
    {
      return FAILED;
    }
  }

  // 입력 메타에서 경로가 되는 값은 DATA_FILE과 ROW_INDEX뿐입니다. 파일 이름 하나가 아니면 설정 창도 열지 않습니다.
  // 파일이 제자리에 있는지는 열 때 ComputeTableReader.source가 봅니다(실행 전에는 아직 없을 수 있습니다).
  private Table readInput () throws IOException
  {
    Map<String, String> meta = readMeta(p_arc);
    for (String key : new String[] {"DATA_FILE", "ROW_INDEX"})
    {
      if (meta.containsKey(key))
      {
        ComputeTableReader.checkName(meta.get(key));
      }
    }
    return readTable(meta);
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
      formula = ComputeFormula.parse(saved.formula, input.columns);
    }
    catch (ComputeFormula.FormulaException e)
    {
      return FAILED;
    }
    m_pbMax = Integer.parseInt(input.meta.get("NUMBER_OF_ROWS"));
    return m_pbMax < 0 ? FAILED : OK;
  }

  private Settings readSettings () throws IOException
  {
    Map<String, String> meta;
    try
    {
      meta = readMeta(n_arc);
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
    Table output = readTable(meta);
    int last = output.columns.length-1;
    if (!output.columns[last].equals(name))
    {
      return null;
    }
    return new Settings(name, text, new Table(meta, Arrays.copyOf(output.columns,last), Arrays.copyOf(output.types,last)));
  }

  private static Table readTable (Map<String, String> meta) throws IOException
  {
    String[] columns = split(meta.get("COLUMN_LIST"));
    if (columns.length == 0)
    {
      throw new IOException("COLUMN_LIST");
    }
    String[] types = new String[columns.length];
    for (int i=0; i<columns.length; i++)
    {
      String[] property = split(meta.get(columns[i]));
      types[i] = property.length == 0 ? "" : property[0];
    }
    return new Table(meta, columns, types);
  }

  public String[] getColumnList ()
  {
    return input == null ? null : input.columns;
  }

  public String[] getColumnType ()
  {
    return input == null ? null : input.types;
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
      ComputeFormula.parse(formula_text, input.columns);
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
    if (!name.equals(name.strip()) || !Charset.defaultCharset().newEncoder().canEncode(name)
        || name.chars().anyMatch(c -> c == '[' || c == ']' || c == '^' || Character.isISOControl(c)))
    {
      return ComputeCodes.NAME_INVALID;
    }
    if (List.of(input.columns).contains(name))
    {
      return ComputeCodes.NAME_DUPLICATE;
    }
    // 입력 메타에 있는 다른 키(예: 열거 값 목록인 <컬럼>_FILTERING_VALUE)도 덮어쓰지 않습니다.
    boolean legacy = List.of(split(input.meta.get("NEW_COLUMN_LIST"))).contains(name);
    return RESERVED.contains(name) || (input.meta.containsKey(name) && !legacy) ? ComputeCodes.NAME_RESERVED
        : ComputeCodes.OK;
  }

  // 설정을 출력 메타에 저장합니다. 바뀐 것이 없으면 결과를 그대로 둡니다. 바뀌었으면 새 메타와 맞지 않는 옛 데이터
  // 파일을 지워, 뒤의 노드가 새 메타로 옛 데이터를 읽지 못하게 합니다(아직 실행하지 않은 상태).
  public int saveSettings (String name, String formula_text)
  {
    try
    {
      if (input == null || !check(name,formula_text).code().equals(ComputeCodes.OK))
      {
        return FAILED;
      }
      Table now = readInput();
      if (!now.sameColumns(input))
      {
        return FAILED;
      }
      input = now;
      if (!CURRENT_NAME.equals(now.meta.get("NEXT_NODE")))
      {
        Map<String, String> previous = new LinkedHashMap<>(now.meta);
        previous.put("NEXT_NODE", CURRENT_NAME);
        replaceMeta(p_arc, previous, List.of());
      }
      saved = readSettings();
      List<Path> result = files(n_arc).subList(0,4);
      boolean unchanged = saved != null && saved.name.equals(name) && saved.formula.equals(formula_text)
          && saved.input.sameColumns(now);
      if (!unchanged || !result.stream().allMatch(Files::exists))
      {
        replaceMeta(n_arc, outputMeta(name,formula_text), result);
        saved = readSettings();
      }
      return OK;
    }
    catch (IOException | RuntimeException e)
    {
      return FAILED;
    }
  }

  private void replaceMeta (String arc, Map<String, String> meta, List<Path> obsolete) throws IOException
  {
    Path target = files(arc).get(4);
    Path temp = files(tempName(arc)).get(4);
    try
    {
      writeMeta(temp, meta);
      for (Path file : obsolete)
      {
        Files.deleteIfExists(file);
      }
      Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE);
    }
    finally
    {
      temp.toFile().delete();
    }
  }

  // 입력 메타를 물려받고(FILTERING_FILE 포함) 데이터 파일과 컬럼을 이 노드의 출력으로 바꿉니다.
  private Map<String, String> outputMeta (String name, String formula_text)
  {
    Map<String, String> meta = new LinkedHashMap<>(input.meta);
    meta.remove("NEXT_NODE");
    for (String column : split(meta.get("NEW_COLUMN_LIST")))
    {
      if (!List.of(input.columns).contains(column))
      {
        meta.remove(column);
      }
    }
    meta.keySet().removeAll(NEW_KEYS);
    int count = input.columns.length+1;
    String[] index = new String[count];
    for (int i=0; i<count; i++)
    {
      index[i] = String.valueOf(i+1);
    }
    meta.put("PREVIOUS_NODE", CURRENT_NAME);
    meta.put("DATA_FILE", n_arc);
    meta.put("ROW_INDEX", n_arc);
    meta.put("NUMBER_OF_COLUMNS", String.valueOf(count));
    meta.put("COLUMN_LIST", String.join("^",input.columns)+"^"+name);
    meta.put("COLUMN_INDEX", String.join("^",index));
    for (String column : input.columns)
    {
      // 정렬·필터 표시는 입력 데이터 파일에 딸린 파일을 가리킵니다. 그대로 두면 C4.5가 없는 파일을 찾습니다.
      String[] property = split(meta.get(column));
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
      if (folder == null || p_arc.equals(n_arc))
      {
        return FAILED;
      }
      int ready = read(true);
      if (ready != OK)
      {
        return ready;
      }
      return compute();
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

  private int compute () throws IOException
  {
    List<Path> temp = files(tempName(n_arc));
    try
    {
      for (Path file : temp)
      {
        Files.deleteIfExists(file);
      }
      if (!writeRows(temp))
      {
        return STOPPED;
      }
      writeMeta(temp.get(4), outputMeta(saved.name,saved.formula));
      if (m_bStop)
      {
        return STOPPED;
      }
      replace(temp, files(n_arc));
      return OK;
    }
    finally
    {
      for (Path file : temp)
      {
        file.toFile().delete();
      }
    }
  }

  // 임시 이름으로 데이터·색인 파일 네 개를 씁니다. 중지했으면 false입니다.
  private boolean writeRows (List<Path> temp) throws IOException
  {
    int rows = m_pbMax;
    int count = input.columns.length;
    long bytes = 0;
    boolean[] used = new boolean[count];
    for (int i=0; i<count; i++)
    {
      used[i] = formula.uses(i);
    }
    try (ComputeTableReader reader = openInput(rows))
    {
      CXMTableSaver saver = newSaver();
      saver.setFileStatus(project, tempName(n_arc));
      try
      {
        // 열지 못한 파일을 여기서 잡지 않으면 행마다 오류가 출력됩니다.
        checkSize(temp, 0, 0, 0);
        for (int row=1; row<=rows; row++)
        {
          if (m_bStop)
          {
            return false;
          }
          bytes += writeRow(reader.row(row), used, saver);
          m_pbValue = row;
        }
      }
      finally
      {
        saver.close();
      }
    }
    // CXMTableSaver는 쓰기 오류를 출력만 하므로 파일 크기로 확인합니다.
    checkSize(temp, bytes, rows, count+1);
    return true;
  }

  private static void checkSize (List<Path> files, long bytes, long rows, int columns) throws IOException
  {
    if (Files.size(files.get(0)) != bytes || Files.size(files.get(1)) != rows*5
        || Files.size(files.get(2)) != rows*2*columns
        || Files.size(files.get(3)) != rows*ComputeTableReader.digits((int) rows))
    {
      throw new IOException("output");
    }
  }

  private ComputeTableReader openInput (int rows) throws IOException
  {
    String data_file = input.meta.get("DATA_FILE");
    String[] column_index = split(input.meta.get("COLUMN_INDEX"));
    if (data_file == null || column_index.length != input.columns.length)
    {
      throw new IOException("input");
    }
    // 데이터 파일의 컬럼 수는 그 파일과 이름이 같은 메타에 있습니다(CXMTableReader와 같음).
    Path data_meta = ComputeTableReader.source(folder.resolve("meta"), data_file, ".meta");
    int data_columns = Integer.parseInt(readMeta(data_meta).get("NUMBER_OF_COLUMNS"));
    return new ComputeTableReader(folder, data_file, input.meta.getOrDefault("ROW_INDEX",p_arc), rows, data_columns,
        Arrays.stream(column_index).mapToInt(Integer::parseInt).toArray());
  }

  // 입력 셀의 바이트를 그대로 옮기고 계산한 값을 붙입니다. 쓴 바이트 수를 돌려줍니다.
  private int writeRow (byte[][] cells, boolean[] used, CXMTableSaver saver) throws IOException
  {
    String[] texts = new String[cells.length];
    int[] sizes = new int[cells.length+1];
    int total = 0;
    for (int i=0; i<cells.length; i++)
    {
      if (used[i])
      {
        texts[i] = new String(cells[i]);
      }
      sizes[i] = cells[i].length;
      total += sizes[i];
    }
    double value = formula.evaluate(texts);
    byte[] computed = (Double.isNaN(value) ? "" : Double.toString(value)).getBytes();
    sizes[cells.length] = computed.length;
    total += computed.length;
    if (total > MAX_ROW_BYTES)
    {
      throw new IOException("row");
    }
    byte[] row = new byte[total];
    int at = 0;
    for (byte[] cell : cells)
    {
      System.arraycopy(cell, 0, row, at, cell.length);
      at += cell.length;
    }
    System.arraycopy(computed, 0, row, at, computed.length);
    saver.createRowData(row, sizes);
    return total;
  }

  // 이전 결과를 .bak으로 옮겨 두고 새 파일을 제자리에 놓습니다. 중간에 실패하면 이전 결과를 되돌립니다.
  // @cc:careful 여러 파일을 한 번에 바꿀 수는 없습니다. 바꾸는 도중 앱이 죽으면 섞일 수 있고, 다시 실행하면 복구됩니다.
  private static void replace (List<Path> temp, List<Path> target) throws IOException
  {
    List<Path> kept = new ArrayList<>();
    List<Path> placed = new ArrayList<>();
    try
    {
      for (int i=0; i<target.size(); i++)
      {
        Path file = target.get(i);
        if (Files.exists(file, LinkOption.NOFOLLOW_LINKS))
        {
          Files.move(file, backup(file), StandardCopyOption.ATOMIC_MOVE);
          kept.add(file);
        }
        Files.move(temp.get(i), file, StandardCopyOption.ATOMIC_MOVE);
        placed.add(file);
      }
    }
    catch (IOException e)
    {
      for (Path file : placed)
      {
        file.toFile().delete();
      }
      for (Path file : kept)
      {
        try
        {
          Files.move(backup(file), file, StandardCopyOption.ATOMIC_MOVE);
        }
        catch (IOException restore)
        {
          e.addSuppressed(restore);
        }
      }
      throw e;
    }
    for (Path file : kept)
    {
      backup(file).toFile().delete();
    }
  }

  private static Path backup (Path file)
  {
    return file.resolveSibling(file.getFileName()+".bak");
  }

  private static String tempName (String arc)
  {
    return arc+".tmp";
  }

  // .data, .ridx, .cidx, .nidx, .meta 순서입니다.
  private List<Path> files (String arc)
  {
    Path index = folder.resolve("index");
    return List.of(folder.resolve("data").resolve(arc+".data"), index.resolve(arc+".ridx"), index.resolve(arc+".cidx"),
        index.resolve(arc+".nidx"), folder.resolve("meta").resolve(arc+".meta"));
  }

  private Map<String, String> readMeta (String arc) throws IOException
  {
    return readMeta(files(arc).get(4));
  }

  private static Map<String, String> readMeta (Path file) throws IOException
  {
    Map<String, String> meta = new LinkedHashMap<>();
    String text = new String(Files.readAllBytes(file), Charset.defaultCharset());
    text.lines().forEach(line -> {
      int open = line.indexOf("[");
      int close = line.indexOf("]");
      if (open >= 0 && close > open)
      {
        meta.put(line.substring(open+1,close), line.substring(close+1));
      }
    });
    return meta;
  }

  private static void writeMeta (Path file, Map<String, String> meta) throws IOException
  {
    StringBuilder text = new StringBuilder();
    meta.forEach((key, value) -> text.append("[").append(key).append("]").append(value).append("\n"));
    Files.deleteIfExists(file);
    Files.write(file, text.toString().getBytes(Charset.defaultCharset()), StandardOpenOption.CREATE_NEW);
  }

  private static String[] split (String value)
  {
    List<String> out = new ArrayList<>();
    StringTokenizer st = new StringTokenizer(value == null ? "" : value, "^");
    while (st.hasMoreTokens())
    {
      out.add(st.nextToken());
    }
    return out.toArray(new String[0]);
  }
}
