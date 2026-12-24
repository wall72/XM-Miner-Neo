package xmminer.xmclient.rest;

import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.DirectoryType;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.FaultDataException;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.FilePath;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XMXNodeFileInfo;

// XMBXNodeFile과 같은 이름·시그니처의 REST 프록시(SPEC-20261224-rest-file-xnode REQ-11, D-1, D-2).
// 골격: 메서드는 아직 비어 있습니다(Plan 9에서 채움).
public final class RemoteXNodeFile {

    private static <T> T todo() {
        throw new UnsupportedOperationException("C8b skeleton");
    }

    public void setProjectInfo(FilePath prj) {
        todo();
    }

    public void disconnect() {
    }

    public void createMetafile(int outputID) {
        todo();
    }

    public void PerformRunning(int outputID) {
        todo();
    }

    public int getProcessedRate() {
        return todo();
    }

    public void stop() {
        todo();
    }

    public void parcingHeaderFile(FilePath hdr) {
        todo();
    }

    public void parcing(String delimiter, int cnamePointer, int ignoreLinePointer) {
        todo();
    }

    public void setAllInfo(XMXNodeFileInfo info) {
        todo();
    }

    public XMXNodeFileInfo getAllInfo() {
        return todo();
    }

    public void fileUpload(String filename, byte[] buf) {
        todo();
    }

    public DirectoryType[] getDirectoryInfo() {
        return todo();
    }

    public String[] getAvailablePatterns() {
        return todo();
    }

    public String[][] getRows(FilePath file, int numberOfRows) throws FaultDataException {
        return todo();
    }

    public String[] getLines(FilePath file, int numOfLines) throws FaultDataException {
        return todo();
    }

    public String[] getDefaultNextLines() throws FaultDataException {
        return todo();
    }

    public String[] getDefaultPreviousLines() throws FaultDataException {
        return todo();
    }
}
