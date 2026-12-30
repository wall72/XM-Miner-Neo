package xmminer.xmclient.xmgraph.xmxnode.xmxnodedb;

import javax.swing.*;
import java.io.*;

import java.awt.*;
import java.awt.event.*;

import xmminer.xmlib.*;
import xmminer.xmclient.*;
import xmminer.xmclient.xmgraph.*;
import xmminer.xmclient.xmgraph.xmxnode.xmxnodedb.*;
import xmminer.xmapi.DbSettings;
import xmminer.xmclient.rest.DbNodeException;
import xmminer.xmclient.rest.RemoteXNodeDB;
import xmminer.xmclient.rest.XmApiException;

public class XMXNodeDB extends XMXNode implements Serializable{

  //start member variables declaration
  JFrame frame;
  XMDialogXNodeDB m_XMDialogXNodeDB;
  transient Thread m_threadRun = null;
  transient Thread m_threadProgress = null;
  JDialog m_dialog;
  int m_pbMin;
  int m_pbMax;
  int m_index;
  boolean m_Changed = false;
  String m_projectname;
  String m_projectpath;

  //end of member variables declaration

  // Constructor
  public XMXNodeDB(int stat){
    super(stat);
  }

  public int OnCreate(){
    return (0);
  }

  public int OnDelete(){
    return (0);
  }

  public static XMGraphElement Create(int stat){
    return(new XMXNodeDB(stat));
  }

  public String toString(){
    return(super.toString() + ".XMXNodeDB");
  }

  public String GetText(){
    return(XMText.get("node.dbExtract"));
  }

  // Operation
  public int OnConnectedFrom(JFrame frame, XMGraph graph, XMGraphElement element){
    return(-1);
  }

  public int OnConnectedTo(JFrame frame, XMGraph graph, XMGraphElement element){
    return(0);
  }

  // Need Implement
  public int OnDisconnectedFrom(JFrame frame, XMGraph graph, XMGraphElement element){
    return(0);
  }

  // Need Implement
  public int OnDisconnectedTo(JFrame frame, XMGraph graph, XMGraphElement element){
    return(0);
  }

  // Serialize
  private void writeObject(ObjectOutputStream out) throws IOException{}

  private void readObject(ObjectInputStream in) throws IOException, ClassNotFoundException{}

  // 서버 객체는 내장 REST 서버로만 부릅니다(SPEC-20261225-rest-db-node REQ-1).
  transient RemoteXNodeDB m_sXNodeDB = null;

  private void SetCORBA(){
    if(m_sXNodeDB == null) {
      m_sXNodeDB = new RemoteXNodeDB();
    }
  }

  // 저장된 설정입니다. 읽지 못하면 알리고 null입니다(REQ-9).
  DbSettings readSettings(JFrame frame, DBExt_Client_Module dcm){
    try{
      return dcm.settings(m_projectname);
    }catch(DbNodeException e){
      showNotice(frame,"Could not read the saved settings. " + e.getMessage());
      return null;
    }
  }

  public boolean GetChanged(){
    return m_Changed;
  }

  public void SetChanged(boolean b){
    m_Changed = b;
  }

  public int Edit(JFrame frame, XMGraph graph){
    SetCORBA();

	frame = frame;

    try{
      m_index = GetOutElement(0, graph).GetUniqueId();
      m_projectname = graph.GetProjectName();
      m_projectpath = graph.GetDirectory();
      DBExt_Client_Module dcm = new DBExt_Client_Module(frame, m_sXNodeDB);
      dcm.startDialog(m_projectname);
      if((dcm.check()) == false ) return(1);
      // 테이블 목록을 못 읽으면 창을 열지 않고 알립니다(SPEC-20261225-db-server-sql REQ-12).
      if(dcm.getTableNames() == null){
        showNotice(frame,"Could not read the table list of the database.");
        return XMGESTAT_EDIT_NOCHANGE;
      }
      DbSettings settings = readSettings(frame, dcm);
      if(settings == null) return XMGESTAT_EDIT_NOCHANGE;
      m_XMDialogXNodeDB = new XMDialogXNodeDB(frame, "DB Extractor V0.9", true, dcm, this, graph, settings);
      Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
      Dimension frameSize = m_XMDialogXNodeDB.getSize();
      if (frameSize.height > screenSize.height) frameSize.height = screenSize.height;
      if (frameSize.width > screenSize.width) frameSize.width = screenSize.width;
      m_XMDialogXNodeDB.setLocation((screenSize.width - frameSize.width) / 2, (screenSize.height - frameSize.height) / 2);
      m_XMDialogXNodeDB.setVisible(true);
	  if(GetChanged() == true) return XMGESTAT_EDIT_CRITICALCHANGE;
	  else return XMGESTAT_EDIT_NOCHANGE;
    }catch(NullPointerException ne){
      JOptionPane.showMessageDialog(frame,"출력할 Data Node가 없습니다!");
      return XMGESTAT_EDIT_NOCHANGE;
    }
  }

  public int SetSchema(XMGraph graph){
    XMVNode outNode;
    if((outNode = (XMVNode)GetOutElement(0, graph)) == null) return(XMGraphElement.XMGESTAT_RUN_ERROR);
    try{
      if(GetChanged()==true){
        m_index = GetOutElement(0, graph).GetUniqueId();
        m_projectname = graph.GetProjectName();
        m_projectpath = graph.GetDirectory();
        return(m_XMDialogXNodeDB.SetSchema() ? 0 : XMGraphElement.XMGESTAT_RUN_ERROR);
      }else{
        return(1);
      }
    }catch(NullPointerException ne){
      return(1);
    }
  }

  public JDialog CreateDialog(JFrame frame){
    return(new XNodeDBDialogPrgBar(frame, this, "DB Extracting...", true));
  }


  // 진행 조회나 중지 요청이 실패해 이번 실행의 결과를 확인할 수 없습니다(SPEC-20261225-rest-db-node REQ-12).
  private transient volatile boolean m_runUnconfirmed;
  private static final String UNCONFIRMED = "DB Extract failed: The run status could not be confirmed.";

  // 진행 창은 실행 스레드가 살아 있는 동안 남습니다. 최대값(행 수)은 실행 스레드가 센 뒤에 알 수 있습니다.
  private void followProgress(Thread worker, XNodeDBDialogPrgBar dialog){
    int prevx = 0;
    int gap = 100;
    dialog.jProgressBar1.setMinimum(m_pbMin);
    try{
      while(worker.isAlive() && !m_runUnconfirmed){
        m_pbMax = m_sXNodeDB.GetPBMax();
        int x = m_sXNodeDB.GetPBValue();
        dialog.jProgressBar1.setMaximum(m_pbMax);
        dialog.jProgressBar1.setValue(x);
        dialog.jLabel2.setText("("+x+"/"+m_pbMax+")");

        if(x == prevx && gap < 5000) gap += 100;
        else if (x != prevx && gap > 100) gap -= 100;
        prevx = x;
        try{
          worker.join(gap);
        }catch (InterruptedException e){}
      }
    }catch(XmApiException e){
      m_runUnconfirmed = true;
      StopRunning();
    }
    // 창이 뜨기 전에 실행이 끝나도 닫히도록 이벤트 스레드에서 닫습니다.
    SwingUtilities.invokeLater(dialog::dispose);
  }

  public boolean IsRunning () {
    return (m_sXNodeDB.IsRunning());
  }

  // 진행 창의 Cancel입니다. 중지를 확인하지 못하면 창을 닫고 Run이 실패를 알립니다.
  void cancelRun(JDialog dialog){
    StopRunning();
    if(m_runUnconfirmed) dialog.dispose();
  }

  public void StopRunning(){
    try{
      m_sXNodeDB.StopRunning();
    }catch(XmApiException e){
      m_runUnconfirmed = true;
    }
  }

  // 돌려주는 값은 이번 실행 스레드가 낸 값입니다. 설정·접속·실행 실패는 ERROR이고, 진행 창의 Cancel이나
  // 창 닫기로 중지한 실행은 "실행 안 함"입니다(SPEC-20261225-db-server-sql REQ-8, REQ-9).
  public int Run(JFrame frame, XMGraph graph){
    if (m_threadRun != null && m_threadRun.isAlive()) return(XMGESTAT_RUN_NORUN);
    SetCORBA();

    XMGraphElement out = GetOutElement(0, graph);
    if (out == null){
      showNotice(frame,"DB Extract has no output data node.");
      return(XMGESTAT_RUN_ERROR);
    }
    m_index = out.GetUniqueId();
    m_projectname = graph.GetProjectName();
    m_projectpath = graph.GetDirectory();

    RemoteXNodeDB server = m_sXNodeDB;
    DBExt_Client_Module dcm = new DBExt_Client_Module(frame, server);
    try{
      dcm.connectSaved(m_projectname);
    }catch(DbNodeException e){
      showNotice(frame,"DB Extract failed: " + e.getMessage());
      return(XMGESTAT_RUN_ERROR);
    }

    // 중지 표시는 실행 스레드를 띄우기 전에 지웁니다.
    m_runUnconfirmed = false;
    try{
      server.InitRunning();
      m_pbMin = server.GetPBMin();
    }catch(XmApiException e){
      showNotice(frame,"DB Extract failed: The run could not be started.");
      return(XMGESTAT_RUN_ERROR);
    }
    JDialog dialog = openProgressDialog(frame);
    m_dialog = dialog;

    int[] result = {XMGESTAT_RUN_ERROR};
    Thread worker = new Thread(() -> result[0] = server.Run(m_projectname, m_index));
    m_threadRun = worker;
    worker.start();
    m_threadProgress = new Thread(() -> followProgress(worker, (XNodeDBDialogPrgBar)dialog));
    m_threadProgress.start();

    showProgressDialog(dialog);
    SetChanged(false);

    // 창을 닫아 실행이 끝나기 전에 돌아왔으면 중지합니다. 서버가 파일을 바꾸기 시작했으면 끝까지 기다립니다.
    try{
      if (!m_runUnconfirmed && worker.isAlive() && server.StopRunning()) return(XMGESTAT_RUN_NORUN);
    }catch(XmApiException e){
      m_runUnconfirmed = true;
    }
    // 확인할 수 없는 실행은 기다리지 않습니다. 실행 스레드가 살아 있는 동안 다음 Run은 "실행 안 함"입니다.
    if (!m_runUnconfirmed){
      try{
        worker.join();
      }catch (InterruptedException e){
        Thread.currentThread().interrupt();
        return(XMGESTAT_RUN_ERROR);
      }
    }
    if (m_runUnconfirmed){
      showNotice(frame, UNCONFIRMED);
      return(XMGESTAT_RUN_ERROR);
    }
    if (result[0] == XMGESTAT_RUN_ERROR){
      String reason = server.GetRunError();
      showNotice(frame, reason == null ? "DB Extract failed." : "DB Extract failed: " + reason);
    }
    return(result[0]);
  }

  // protected: headless 테스트가 창 없는 대역을 돌려줍니다.
  protected JDialog openProgressDialog(JFrame frame){
    JDialog dialog = CreateDialog(frame);
    dialog.setSize(400, 120);
    Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
    Dimension dialogSize = dialog.getSize();
    if (dialogSize.height > screenSize.height) dialogSize.height = screenSize.height;
    if (dialogSize.width > screenSize.width) dialogSize.width = screenSize.width;
    dialog.setLocation((screenSize.width - dialogSize.width) / 2, (screenSize.height - dialogSize.height) / 2);
    return dialog;
  }

  protected void showProgressDialog(JDialog dialog){
    dialog.show();
  }

  protected void showNotice(JFrame frame, String message){
    JOptionPane.showMessageDialog(frame, message);
  }
}