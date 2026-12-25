package xmminer.xmclient.xmgraph.xmxnode.xmxnodedb;

import xmminer.xmclient.*;
import xmminer.xmclient.xmgraph.xmxnode.xmxnodedb.*;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodedb.*;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodedb.XMBXNodeDB;

import javax.swing.*;
import java.io.*;
import java.awt.*;
import java.awt.Dimension;
import java.awt.Toolkit;
import java.util.Vector;

public class DBExt_Client_Module {

  //start member variables declaration
  XMBXNodeDB _BND ;
  XMDialogXNodeDB _DD;
  JFrame _Frame;
  p_Tree pt;
  boolean bb = false;
  //end of member variables declaration

  //Constructor
  public DBExt_Client_Module(JFrame frame, XMBXNodeDB bnd){
    _Frame = frame;
    _BND = bnd;
  }

  public void setCORBA(XMBXNodeDB bnd){
    _BND = bnd;
  }

  public void startDialog(String projectname){
    DBLogin_Dialog s = new DBLogin_Dialog(_Frame, "Connect to DataBase",true,this, projectname);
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
  public String getSql(Vector columns, Vector tables) throws XNodeDBException{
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
    return _BND.sqlGenView(rowNum, tabName, rowSet);
  }

  //선택한 열·테이블의 결과를 로우 단위로 부분 select 할때 쓰는 펑션
  public Object[][] sqlGenPreview(String[] colList, String[] tabList, int rowSet) throws XNodeDBException{
    return _BND.sqlGenPreview(colList, tabList, rowSet);
  }

  public String[][] sqlQuery(String tabName){
    return _BND.sqlQuery(tabName);
  }

/*  public void sqlGenExe(String[] colList, String[] tabList, String sql, int index){
    _BND.sqlGenExe(colList, tabList,sql, index);
  }*/

  public void dbConnect(String driver, String url, String loginID, String password)  throws XNodeDBException{
    _BND.dbConnect(driver, url, loginID, password);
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

  public void XnodeDBMetaDataSave(String key, String val, String projectname){
    _BND.setProfile(key, val, projectname);
  }

  public void XnodeDBMetaDataSave(String key, String[] val, String projectname){
    _BND.setProfiles(key, val, projectname);
  }

  public String XnodeDBMetaDataRead(String key, String projectname){
    return _BND.getProfile(key, projectname);
  }

  public String[] XnodeDBMetaDataReads(String key, String projectname){
    return _BND.getProfiles(key, projectname);
  }

  public void MetaDataCreate(String[] colList, String[] tabList, String[] typeList, int index, String projectname)
      throws XNodeDBException{
    _BND.MetaDataCreate(colList, tabList, typeList, index, projectname);
  }
}
