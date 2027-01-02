
//Title:        XM-Miner
//Version:
//Copyright:    Copyright (c) 1999
//Author:       Yong Uk Song
//Company:      DIS
//Description:  XM-Miner

package xmminer.xmclient.xmlib;

import xmminer.xmclient.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class XMCORBATable
{
  private static final Logger logger = LoggerFactory.getLogger(XMCORBATable.class);

  transient String m_columnNames[];
  transient int m_nColumns, m_nRows;

  transient int m_page;
  transient String m_cColumnNames[];
  transient int m_cRowNumber;
  transient int m_cNColumns, m_cNRows;
  transient String m_cRowData[][];

  public XMCORBATable(String projectPath, String projectName, String metaFilename, int id) throws Exception
  {
    try
    {
      SetCORBA();

	  logger.debug("{}, {}, {}, {}", projectPath, projectName, metaFilename, id);

      m_sCORBATable.Initialize(projectPath, projectName, metaFilename, id);

	  logger.debug("constructor");

      m_columnNames = m_cColumnNames = m_sCORBATable.GetColumnNames();
      m_nColumns = m_cNColumns = (m_columnNames == null) ? 0 : m_columnNames.length;
      m_nRows = m_sCORBATable.GetNumberOfRows();
    }
    catch (Exception e)
    {
      m_columnNames = m_cColumnNames = null;
      m_nColumns = m_cNColumns = m_nRows = 0;
      throw(e);
    }
  }

  // CORBA
  //transient xmminer.xmvbj.xmlib.XMBCORBATable m_sCORBATable = null;
  // 내장 서버의 REST 프록시입니다(SPEC-20261223-rest-table-vnode REQ-9).
  transient xmminer.xmclient.rest.RemoteCorbaTable m_sCORBATable = null;

  private void SetCORBA()
  {
    if (m_sCORBATable == null)
    {
      // Get the manager Id
      // Locate an account manager. Give the full POA name and the servant ID.
        //m_sCORBATable = xmminer.xmvbj.xmlib.XMBCORBATableHelper.bind(XMMiner.m_orb, "/xmminer_poa", "XMCORBATable".getBytes());
        m_sCORBATable = new xmminer.xmclient.rest.RemoteCorbaTable();
    }
  }

  public int Initialize(String[] queryColumnNames, int page)
  {
	  logger.debug("initialize");
    SetQueryColumns(queryColumnNames);

    m_page = page;
    m_cRowNumber = 0;
    m_cNRows = (m_page <= 0) ? 128 : m_page;
    m_cRowData = (m_sCORBATable == null) ? null : m_sCORBATable.GetRows(m_cRowNumber, m_cNRows);
    return((m_sCORBATable == null) ? 1 : 0);
  }

  public void Finalize()
  {
    if (m_sCORBATable != null)
    {
      m_sCORBATable.Finalize();
    }
  }

  // No Buffering

  public String GetProfile(String name)
  {
    return((m_sCORBATable == null) ? null : m_sCORBATable.GetProfile(name));
  }

  public String[] GetProfiles(String name)
  {
    return((m_sCORBATable == null) ? null : m_sCORBATable.GetProfiles(name));
  }

  public int SetQueryColumns(String[] columnNames)
  {
    m_cColumnNames = (columnNames == null) ? m_columnNames : columnNames;
    m_cNColumns = m_cColumnNames.length;
    return((m_sCORBATable == null) ? -1 : m_sCORBATable.SetQueryColumns(m_cColumnNames));
  }

  // Buffering

  public int GetRowCount()
  {
    return(m_nRows);
  }

  public int GetColumnCount()
  {
    return(m_cNColumns);
  }

  public String GetColumnName(int col)
  {
    return(m_cColumnNames[col]);
  }

  public Class GetColumnClass(int c)
  {
    return((m_cRowData.length <= 0) ? null : m_cRowData[0][c].getClass());
  }

  public Object GetValueAt(int row, int col)
  {
    if (row < m_cRowNumber)
    {
      int bottom = m_cRowNumber - m_cNRows;
      if (bottom < 0) bottom = 0;
      m_cRowNumber = (bottom >= row) ? row : bottom;
      m_cRowData = m_sCORBATable.GetRows(m_cRowNumber, m_cNRows);
    }
    else if (row >= m_cRowNumber + m_cNRows)
    {
      m_cRowNumber = row;
      m_cRowData = m_sCORBATable.GetRows(m_cRowNumber, m_cNRows);
    }
    return(m_cRowData[row - m_cRowNumber][col]);
  }

  public String[][] GetAllRows(){
    return m_sCORBATable.GetAllRows();
  }

  public String[] GetAllCols(){ return m_columnNames; }

  public void SaveAllRows(){
    m_sCORBATable.SaveAllRows();
  }
}
