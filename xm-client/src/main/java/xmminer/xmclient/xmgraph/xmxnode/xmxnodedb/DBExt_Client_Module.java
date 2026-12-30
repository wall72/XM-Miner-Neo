package xmminer.xmclient.xmgraph.xmxnode.xmxnodedb;

import xmminer.xmapi.DbSettings;
import xmminer.xmclient.XMText;
import xmminer.xmclient.rest.DbNodeException;
import xmminer.xmclient.rest.RemoteXNodeDB;

import javax.swing.*;
import java.awt.*;
import java.awt.Dimension;
import java.awt.Toolkit;
import java.util.Vector;

public class DBExt_Client_Module {

  //start member variables declaration
  RemoteXNodeDB _BND ;
  XMDialogXNodeDB _DD;
  JFrame _Frame;
  p_Tree pt;
  boolean bb = false;
  //end of member variables declaration

  //Constructor
  public DBExt_Client_Module(JFrame frame, RemoteXNodeDB bnd){
    _Frame = frame;
    _BND = bnd;
  }

  public void setCORBA(RemoteXNodeDB bnd){
    _BND = bnd;
  }

  public void startDialog(String projectname){
    DBLogin_Dialog s = new DBLogin_Dialog(_Frame, XMText.get("db.title.connect"),true,this, projectname);
    Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
    Dimension frameSize = s.getSize();
    if (frameSize.height > screenSize.height) frameSize.height = screenSize.height;
    if (frameSize.width > screenSize.width) frameSize.width = screenSize.width;
    s.setLocation((screenSize.width - frameSize.width) / 2, (screenSize.height - frameSize.height) / 2);
    s.setVisible(true);
  }

  public p_Tree tree_prievew(XMDialogXNodeDB _DD){
    pt = new p_Tree(_DD, this);
    return pt;
  }

/*------------------------ / Server Module 호출하는 Function 모음 / ------------------------*/
  // SQL은 서버가 열·테이블 목록에서 만듭니다(SPEC-20261225-db-server-sql REQ-1).
  public String getSql(Vector columns, Vector tables) throws DbNodeException{
    return _BND.getSql(toArray(columns), toArray(tables));
  }

  private static String[] toArray(Vector values){
    String[] s = new String[values.size()];
    for (int i=0; i<s.length; i++) s[i] = (String)values.elementAt(i);
    return s;
  }

  public String[] getColumnAll(String tab_name){
    return _BND.getColumnAll(tab_name);
  }

  public String[] getFKTable(String tab_name){
    return _BND.getFKTable(tab_name);
  }

  public String[] getColumnList(String tabName){
    return _BND.getColumnList(tabName);
  }

  //한개 테이블의 모든 컬럼을 로우 단위로 부분 select 할때 쓰는 펑션
  public Object[][] sqlGenView(String rowNum, String tabName, int rowSet){
    return _BND.sqlGenView(tabName, rowSet);
  }

  //선택한 열·테이블의 결과를 로우 단위로 부분 select 할때 쓰는 펑션
  public Object[][] sqlGenPreview(String[] colList, String[] tabList, int rowSet) throws DbNodeException{
    return _BND.sqlGenPreview(colList, tabList, rowSet);
  }

  public String[][] sqlQuery(String tabName){
    return _BND.sqlQuery(tabName);
  }

  // 접속에 성공하면 서버가 접속 정보를 저장합니다(SPEC-20261225-rest-db-node REQ-4).
  public void dbConnect(String projectname, String url, String loginID, String password, boolean resetSettings)
      throws DbNodeException{
    _BND.connect(projectname, url, loginID, password, resetSettings);
    bb = true;
  }

  // 저장된 접속 정보로 접속합니다. 비밀번호는 서버만 읽습니다(REQ-7).
  public void connectSaved(String projectname) throws DbNodeException{
    _BND.connectSaved(projectname);
    bb = true;
  }

  public void dbDisConnect(){
    _BND.dbDisConnect();
  }

  public String[] getTableNames(){
    return _BND.getTableNames();
  }

  public boolean check(){
    return bb;
  }

  public Vector str2Vec(String input[]) {
    Vector v = new Vector();
    int size = input.length;
    for (int i=0; i<size; i++) v.addElement(input[i]);
    return v;
  }

  // 저장된 URL과 로그인 ID입니다. 없으면 null입니다.
  public String[] loginInfo(String projectname) throws DbNodeException{
    return _BND.loginInfo(projectname);
  }

  public DbSettings settings(String projectname) throws DbNodeException{
    return _BND.settings(projectname);
  }

  public void saveSettings(String projectname, String[] colList, String[] typeList, String[] tabList, int index,
      int treeRow) throws DbNodeException{
    _BND.saveSettings(projectname, colList, typeList, tabList, index, treeRow);
  }
}
