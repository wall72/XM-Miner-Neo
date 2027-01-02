package xmminer.xmclient.xmgraph.xmxnode.xmxnodefile;

import javax.swing.*;
import java.io.*;
import java.awt.*;
import java.awt.Point;
import java.util.concurrent.atomic.AtomicInteger;

import xmminer.xmclient.*;
import xmminer.xmclient.xmgraph.*;
import xmminer.xmclient.xmgraph.xmxnode.xmxnodefile.*;

import xmminer.xmclient.xmgraph.xmxnode.xmxnodefile.corbautil.*;
import xmminer.xmclient.xmgraph.xmxnode.xmxnodefile.xmscrutil.*;
import xmminer.xmclient.xmgraph.xmxnode.xmxnodefile.filexscr.*;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class XMXNodeFile extends XMXNode implements Serializable, Runnable
{
  // @cc:careful 옛 저장본에 든 값입니다. 바꾸면 옛 프로젝트가 열리지 않습니다(ProjectClassSerialVersionTest).
  private static final long serialVersionUID = -3169462679518822315L;
  private static final Logger logger = LoggerFactory.getLogger(XMXNodeFile.class);

  CorbaAgent agent = null;
  XMXNodeFileInfo info = null;

  // Constructors
  public XMXNodeFile(int stat)
  {
    super(stat);
    logger.debug("create XMXNodeFile .....");
    init();
  }
  private void init()
  {
    info = new XMXNodeFileInfo();
    String[] s = { "" };
    info.srcdata = new FilePath(s, "");
    info.ignoreLinePointer = -1;
    info.columnNameLinePointer = -1;
    info.hdrdata = new FilePath(s, "");
    info.delimiter = ",";
    info.nullvalue = "";
    info.datePattern = "yyyy-MM-dd";
    info.numberOfColumns = -1;
    info.columnInfo = new ColumnInfoType[1];
    info.columnInfo[0] = new ColumnInfoType("", "STRING", false);
    info.enumList = new EnumerationType[1];
    info.enumList[0] = new EnumerationType();
    info.enumList[0].key = "";
    info.enumList[0].values = s;
  }

  public static XMGraphElement Create(int stat)
  {
    logger.debug("Create[XMXNodeFile] is called .....");
    return(new XMXNodeFile(stat));
  }

  // Serialize
  private void writeObject(ObjectOutputStream out) throws IOException
  {
    	out.writeObject(info);
  }

  private void readObject(ObjectInputStream in) throws IOException, ClassNotFoundException
  {
    	info = (XMXNodeFileInfo)in.readObject();
  }

  public String toString()
  {
    return(super.toString() + ".XMXNodeFile");
  }

  public String GetText()
  {
    return(XMText.get("node.fileExtract"));
  }

  // Operation
  public int OnConnectedFrom(XMGraphElement element)
  {
  	return -1;
  }

  public int OnConnectedTo(XMGraphElement element)
  {
  	return 0;
  }

  // Paint

  //xmminer.xmvbj.xmgraph.xmxnode.xmxnodefile.XMBXNodeFile m_sXNodeFile = null;
  // 서버 객체 대신 REST 프록시입니다(SPEC-20261224-rest-file-xnode REQ-11).
  transient xmminer.xmclient.rest.RemoteXNodeFile m_sXNodeFile = null;

  // CORBA
  private void SetCORBA()
  {
  	 		if (m_sXNodeFile == null) {
   				//m_sXNodeFile = XMBXNodeFileHelper.bind(XMMiner.m_orb, "/xmminer_poa", "XMXNodeFile".getBytes());
				m_sXNodeFile = new xmminer.xmclient.rest.RemoteXNodeFile();
			}
  }// end of SetCorba

  // 편집을 취소하면 되돌릴 info를 잠시 두는 파일입니다. 작업 디렉터리가 아니라 앱 홈의 사용자 폴더에 둡니다
  // (SPEC-20261222-client-resources-run AC-12).
  static final String TEMP_FILE = "xmxnodefile.tmp";

  static String tempFilePath()
  {
      return System.getProperty("minerdir") + "/xmminer/user/" + TEMP_FILE;
  }

  private void save(String filename)
  {
      try {
          FileOutputStream fout = new FileOutputStream(filename);
          ObjectOutputStream out = new ObjectOutputStream(fout);
          out.writeObject(info);
          out.close();
      } catch (Exception e) {}
  }
  private void restore(String filename)
  {
      // null·거절·실패는 메모리의 info를 둡니다(SPEC-20261225-open-project-guard REQ-8).
      try (FileInputStream fin = new FileInputStream(filename);
           ObjectInputStream in = ProjectStreams.tempInfo(fin)) {
          if (in.readObject() instanceof XMXNodeFileInfo read) info = read;
      } catch (Exception | StackOverflowError | OutOfMemoryError e) {}
  }
  private void delete(String filename)
  {
      try {
          File file = new File(filename);
          file.delete();
      } catch (Exception e) {  }
  }//// end of delete

  // Set Schema
  public int SetSchema(XMGraph graph)
  {
    XMVNode outNode;
    if((outNode = (XMVNode)GetOutElement(0, graph)) == null) return XMGESTAT_RUN_ERROR;
   		try {
   				int outputID = GetOutElement(0, graph).GetUniqueId();
   				m_sXNodeFile.createMetafile(outputID);
		} catch (NullPointerException ne) {
				CXMDialog.errorDialog(new JPanel(), XMText.get("file.noOutputNode"));
				return(1);
		} catch (xmminer.xmclient.rest.XmApiException e) {
				// 서버에 닿지 않거나 서버가 임시 메타를 쓰지 못했습니다. 안내는 부르는 쪽이 띄웁니다(GetSchema, updateSchema).
				return XMGESTAT_RUN_ERROR;
		}
    	return(0);
  }

  // 설정 창에서 확인을 누른 뒤 임시 메타를 만듭니다. 만들지 못하면 notice로 알립니다. 출력을 잇기 전의 설정은 정상이라
  // 알리지 않습니다.
  private void updateSchema(XMGraph graph, java.util.function.Consumer<String> notice)
  {
      if (GetOutElement(0, graph) != null && SetSchema(graph) == XMGESTAT_RUN_ERROR) {
          notice.accept(XMText.singleLine(XMText.format("notice.cannotGetSchema", GetName())));
      }
  }

  // Edit
  public int Edit(JFrame frame, XMGraph graph)
  {
    		logger.debug("Edit is called....");
    		SetCORBA();

    		String str[] = {System.getProperty("minerdir") + "/xmminer/user/"};//"/XM-Miner/xmminer/user"); 수정 2002.09.22
    		m_sXNodeFile.setProjectInfo(new FilePath(str, graph.GetProjectName()));
    		agent = new CorbaAgent(m_sXNodeFile, graph.GetProjectName());
    		logger.debug("corbaAgent create is OK");

            int result = finishEdit(() -> showEditDialog(frame), () -> updateSchema(graph, message -> CXMDialog.errorDialog(frame, message)));
            m_sXNodeFile.disconnect();
            return result;
  }

  private java.util.List<?> showEditDialog(JFrame frame)
  {
    		agent.setAllInfo(info);

    		InputFrame frame1 = new InputFrame();
            ModifyDialog edit = new ModifyDialog(frame, frame1, XMText.get("file.title.extractor") + " V1.0", true, agent, info, new Point(50,50));

            Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
            Dimension dialogSize = edit.getSize();
            if (dialogSize.height > screenSize.height) dialogSize.height = screenSize.height;
            if (dialogSize.width > screenSize.width) dialogSize.width = screenSize.width;
            edit.setLocation((screenSize.width - dialogSize.width) / 2, (screenSize.height - dialogSize.height) / 2);
            edit.setVisible(true);
            return frame1.inputValues;
  }

  // 편집 창을 띄우고 결과를 반영합니다. 창 없이 테스트하려고 뺐습니다. 창의 결과 목록은 [OK, info], [CANCEL]이고
  // X로 닫으면 비어 있습니다(취소와 같음). 창과 그 패널이 쓴 임시 파일은 어떻게 끝나든 여기서 지웁니다.
  private int finishEdit(java.util.function.Supplier<java.util.List<?>> showDialog, Runnable setSchema)
  {
      try {
          save(tempFilePath());
          java.util.List<?> values = showDialog.get();
          if (!values.isEmpty() && "OK".equals(values.get(0))) {
              info = (XMXNodeFileInfo)values.get(1);
              setSchema.run();
              return XMGESTAT_EDIT_CRITICALCHANGE;
          }
          restore(tempFilePath());
          return XMGESTAT_EDIT_NOCHANGE;
      } finally {
          // 편집 창(ModifyPanel, HeaderSetPanel)이 같은 폴더에 쓰는 파일까지입니다.
          for (String name : new String[] { TEMP_FILE, "xmxnodefile2.tmp", "xnodefilehsp.tmp" }) {
              delete(System.getProperty("minerdir") + "/xmminer/user/" + name);
          }
      }
  }

  public int Run(JFrame frame, XMGraph graph)
  {
    			SetCORBA();
    		String str[] = {System.getProperty("minerdir") + "/xmminer/user/"};//"/XM-Miner/xmminer/user"); 수정 2002.09.22
    			AtomicInteger result = new AtomicInteger(XMGESTAT_RUN_NORUN);
    			m_result = result;
    			try {
    				m_sXNodeFile.setProjectInfo(new FilePath(str, graph.GetProjectName()));

    				agent = new CorbaAgent(m_sXNodeFile, graph.GetProjectName());
    				//System.out.println("corbaAgent create is OK");

    				agent.setAllInfo(info);

    				logger.debug("Perform Running ....");
    				int outputID = GetOutElement(0, graph).GetUniqueId();
    				agent.extract(outputID);
    				logger.debug("extract ....");
			//    if (thread == null) thread = new Thread(this);
    				// 시작하지 못했을 때 창이 남지 않도록 시작한 뒤에 만듭니다.
    				dialog = (XMDialogXNodeFile)CreateDialog(frame);
    				thread = new Thread(() -> watchRun(result));
    				thread.start();

                    dialog.setSize(400, 120);
                    Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
                    Dimension dialogSize = dialog.getSize();
                    if (dialogSize.height > screenSize.height) dialogSize.height = screenSize.height;
                    if (dialogSize.width > screenSize.width) dialogSize.width = screenSize.width;
                    dialog.setLocation((screenSize.width - dialogSize.width) / 2, (screenSize.height - dialogSize.height) / 2);
                    dialog.setVisible(true);
				} catch (NullPointerException ne) {
					CXMDialog.errorDialog(new JPanel(), XMText.get("file.noOutputNode"));
					return 1;
				} catch (xmminer.xmclient.rest.XmApiException e) {
					// 서버에 닿지 않거나 서버가 시작을 거절했습니다(중지 직후의 RUN_ACTIVE 등). 안내는 부르는 쪽이 띄웁니다.
					return XMGESTAT_RUN_ERROR;
				}
    			m_sXNodeFile.disconnect();

			return(runResult());

  }// end of Run



  // Run
  public JDialog CreateDialog(JFrame frame)
  {
    return (JDialog)new XMDialogXNodeFile(frame, this, XMText.get("file.title.extracting"), true);
    //return(null);
  }

  Thread thread = null;
  XMDialogXNodeFile dialog = null;
  public void start()
  {
      if (thread == null) {
          thread = new Thread(this);
          thread.start();
      }
  }

  public void run()
  {
    AtomicInteger result = new AtomicInteger(XMGESTAT_RUN_NORUN);
    m_result = result;
    watchRun(result);
  }

  // 실행 하나의 진행 창을 끝까지 돌리고 결과를 그 실행의 result에만 적습니다. X로 창만 닫은 앞 실행의 스레드가 나중에
  // 끝나도 새 실행의 결과는 바뀌지 않습니다.
  private void watchRun(AtomicInteger result)
  {
    CorbaAgent extraction = agent;
    JProgressBar progressBar = dialog.jProgressBar1;

    int min = 0;
    int max = 100;
    progressBar.setMinimum(min);
    progressBar.setMaximum(max);
    progressBar.setValue(min);

    XMDialogXNodeFile shown = dialog;
    try {
      logger.debug("Processed Rate ....");
      watchProgress(result, extraction::getRate, extraction::isExtracted, progressBar::setValue);
      logger.debug("Running end....");
    } catch (InterruptedException e) {
        logger.error("watchRun failed: {}", e.getMessage());
    } catch (RuntimeException e) {
        // 중지는 읽던 호출도 끊습니다. 그때는 실패가 아니라 중지입니다.
        result.set(stopRequseted ? XMGESTAT_RUN_NORUN : XMGESTAT_RUN_ERROR);
    } finally {
      // @cc:careful 창은 이벤트 스레드에서 닫습니다. 바로 닫으면 창이 뜨기 전에 끝난 추출에서 모달 창이 닫히지 않습니다.
      SwingUtilities.invokeLater(shown::quit);
    }
  }

  private boolean stopRequseted=false;

  // 마지막 실행의 결과입니다. 진행 창이 Stop이나 X로 먼저 닫히면 XMGESTAT_RUN_NORUN으로 남습니다. 실행마다 새로 만듭니다.
  // @cc:careful transient여야 저장 형식에 들어가지 않습니다(SPEC-20261226-visible-defects REQ-12).
  private transient volatile AtomicInteger m_result;

  private void watchProgress(AtomicInteger result, java.util.function.IntSupplier rate,
      java.util.function.BooleanSupplier extracted, java.util.function.IntConsumer progress)
      throws InterruptedException
  {
      int value;
      stopRequseted = false;
      while ( 	((value = rate.getAsInt()) < 95) && (!stopRequseted) ) {
          progress.accept(value);
          Thread.sleep(2000);
      }
      // 진행률은 실패한 추출도 100으로 끝납니다. 끝 상태를 확인하기 전에는 성공으로 적지 않습니다.
      if (!stopRequseted) {
          result.set(extracted.getAsBoolean() ? XMGESTAT_RUN_SUCCESS : XMGESTAT_RUN_ERROR);
      }
  }

  private int runResult()
  {
      AtomicInteger result = m_result;
      return result == null ? XMGESTAT_RUN_NORUN : result.get();
  }

  public void requestStop()
  {
  		stopRequseted = true;
  }

  public void StopRunning()
  {
    logger.debug("Stop Running ...");
    requestStop();
    thread.interrupt();
    agent.stop();
  }// end of StopRunning


}// end of Class
