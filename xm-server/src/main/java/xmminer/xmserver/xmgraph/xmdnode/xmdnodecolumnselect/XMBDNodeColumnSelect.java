package xmminer.xmserver.xmgraph.xmdnode.xmdnodecolumnselect;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;

import xmminer.xmlib.xmtable.*;
import xmminer.xmserver.xmgraph.xmdnode.xmdatamanage.*;

public class XMBDNodeColumnSelect 
{
  private String current_name = "XMDNodeColumnSelect";  
  private String[] column_list;
  private String[] column_type;
  private String[] average_value;
  private String[] max_value;
  private String[] min_value;
  private String[] max_frequency_value;
  private String[] miss_percent;
  private boolean cal_dialog_open;
  private CXMColumnSelectMetaDataManager cdm;  
  	
  public XMBDNodeColumnSelect(){
    super();
//	init();
  }


  public int setFileStatus (java.lang.String project_name, java.lang.String previous_arc, java.lang.String next_arc) 
  {      
      cdm = new CXMColumnSelectMetaDataManager();      
      int r = cdm.setMetaData(project_name,previous_arc, next_arc, current_name);   
      if (r!=0)
      {
           return(1);
      }
      else
      {
          column_list = cdm.getColumnList();      
          column_type = cdm.getColumnType();
          average_value = cdm.getAverageValue();    
          max_value = cdm.getMaxValue();    
          min_value = cdm.getMinValue();    
          max_frequency_value = cdm.getMaxFreqValue();      
          miss_percent = cdm.getMissPercent();      
          cal_dialog_open = cdm.getCalDialogOpen();	
          return(0);
      }
  }

  public void close () 
  {
    cdm.close();
  }

  // 설정한 출력(next_arc)의 .nidx와 NUMBER_OF_ROWS를 지금 입력(previous_arc)의 것으로 바꿉니다. 0은 성공(이 노드가
  // 설정하지 않은 출력이면 아무것도 바꾸지 않음), 1은 실패이며 출력은 그대로입니다
  // (SPEC-20261225-file-node-row-count REQ-6, REQ-7, REQ-8). 프로젝트·arc 이름은 호출자가 검사합니다.
  // @cc:careful 두 파일을 임시 파일에 다 만든 뒤 이름을 바꿉니다. 둘째 이름 바꾸기만 실패하면 색인만 바뀝니다.
  public int refreshRowIndex (String project_name, String previous_arc, String next_arc)
  {
      Path project = Paths.get(System.getProperty("minerdir") + "/xmminer/user/", project_name);
      Path outputMeta = project.resolve("meta").resolve(next_arc + ".meta");
      Path index = project.resolve("index");
      Path indexCopy = index.resolve(next_arc + ".nidx.tmp");
      Path metaCopy = project.resolve("meta").resolve(next_arc + ".meta.tmp");
      try
      {
          if (!Files.exists(outputMeta))
          {
              return 0;
          }
          // 메타는 바이트를 그대로 두려고 ISO-8859-1로 읽고 씁니다.
          List<String> output = new ArrayList<>(Files.readAllLines(outputMeta, StandardCharsets.ISO_8859_1));
          if (!current_name.equals(metaValue(output, "PREVIOUS_NODE")))
          {
              return 0;
          }
          List<String> input = Files.readAllLines(project.resolve("meta").resolve(previous_arc + ".meta"),
                  StandardCharsets.ISO_8859_1);
          String rowIndex = metaValue(input, "ROW_INDEX");
          String rows = metaValue(input, "NUMBER_OF_ROWS");
          if (rowIndex == null || rows == null || !isFileName(rowIndex))
          {
              return 1;
          }
          Path source = index.resolve(rowIndex + ".nidx");
          // 링크가 index 폴더 밖을 가리키면 거절합니다. 파일이 없으면 toRealPath가 던집니다.
          if (!Files.isRegularFile(source) || !source.toRealPath().getParent().equals(index.toRealPath()))
          {
              return 1;
          }

          String rowsLine = "[NUMBER_OF_ROWS]" + rows;
          if (metaValue(output, "NUMBER_OF_ROWS") == null)
          {
              output.add(rowsLine);
          }
          output.replaceAll(line -> line.startsWith("[NUMBER_OF_ROWS]") ? rowsLine : line);
          Files.deleteIfExists(indexCopy);
          Files.copy(source, indexCopy);
          Files.deleteIfExists(metaCopy);
          Files.write(metaCopy, (String.join("\n", output) + "\n").getBytes(StandardCharsets.ISO_8859_1),
                  StandardOpenOption.CREATE_NEW);
          Files.move(indexCopy, index.resolve(next_arc + ".nidx"), StandardCopyOption.ATOMIC_MOVE);
          Files.move(metaCopy, outputMeta, StandardCopyOption.ATOMIC_MOVE);
          return 0;
      }
      catch (IOException e)
      {
          return 1;
      }
      finally
      {
          indexCopy.toFile().delete();
          metaCopy.toFile().delete();
      }
  }

  private static String metaValue (List<String> lines, String key)
  {
      String prefix = "[" + key + "]";
      for (String line : lines)
      {
          if (line.startsWith(prefix))
          {
              return line.substring(prefix.length());
          }
      }
      return null;
  }

  // 메타의 ROW_INDEX는 index 폴더 안의 파일 이름 하나여야 합니다.
  private static boolean isFileName (String name)
  {
      return !name.isEmpty() && !name.equals(".") && !name.equals("..")
              && name.chars().noneMatch(c -> c == '/' || c == '\\' || c == ':' || Character.isISOControl(c));
  }

  public java.lang.String[] getColumnList ()
  {
    return column_list;
  }

  public java.lang.String[] getColumnType () 
  {
    return column_type;
  }

  public java.lang.String[] getAverageValue () 
  {
    return average_value;
  }

  public java.lang.String[] getMaxValue () 
  {
    return max_value;
  }

  public java.lang.String[] getMinValue () 
  {
    return min_value;
  }

  public java.lang.String[] getMaxFreqValue () 
  {
    return max_frequency_value;
  }

  public java.lang.String[] getMissPercent () 
  {
    return miss_percent;
  }
  
  public void setNewColumnList (java.lang.String[] i_str) 
  {
    cdm.setNewColumnList(i_str);
  }
  
  public boolean getCalDialogOpen () 
  {
    return cal_dialog_open;
  }

//  public static ServerMonitorPage monitor = null;
//  private void init() {
//    java.util.ResourceBundle res = java.util.ResourceBundle.getBundle("xmminer.xmserver.ServerResources");
//    String name = "XMBDNodeColumnSelect";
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