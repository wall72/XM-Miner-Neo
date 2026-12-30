package xmminer.xmserver.rest;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.DirectoryType;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.FaultDataException;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.FilePath;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XMBXNodeFile;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XMXNodeFileInfo;

// 레거시 메서드 호출을 세는 파일 X노드(SPEC-20261224-rest-file-xnode AC-1, AC-2, AC-4). 동작은 레거시 그대로입니다.
class RecordingXNodeFile extends XMBXNodeFile {

    final Map<String, AtomicInteger> calls = new ConcurrentHashMap<>();

    private void count(String name) {
        calls.computeIfAbsent(name, k -> new AtomicInteger()).incrementAndGet();
    }

    int count(String... names) {
        int n = 0;
        for (String name : names) {
            AtomicInteger c = calls.get(name);
            n += c == null ? 0 : c.get();
        }
        return n;
    }

    // 파일을 읽거나 쓰는 메서드(경로 거절 때 0회여야 함)입니다.
    int fileCalls() {
        return count("getLines", "getRows", "getDefaultNextLines", "getDefaultPreviousLines", "parcingHeaderFile",
                "readHeaderFile", "parcing", "createMetafile", "extract", "PerformRunning", "fileUpload", "setAllInfo");
    }

    @Override
    public void setProjectInfo(FilePath prj) {
        count("setProjectInfo");
        super.setProjectInfo(prj);
    }

    @Override
    public void setAllInfo(XMXNodeFileInfo info) {
        count("setAllInfo");
        super.setAllInfo(info);
    }

    @Override
    public void parcingHeaderFile(FilePath hdr) {
        count("parcingHeaderFile");
        super.parcingHeaderFile(hdr);
    }

    @Override
    public XMXNodeFileInfo readHeaderFile(FilePath hdr) {
        count("readHeaderFile");
        return super.readHeaderFile(hdr);
    }

    @Override
    public void parcing(String delimiter, int cnamePointer, int ignoreLinePointer) {
        count("parcing");
        super.parcing(delimiter, cnamePointer, ignoreLinePointer);
    }

    @Override
    public void createMetafile(int outputID) {
        count("createMetafile");
        super.createMetafile(outputID);
    }

    @Override
    public void PerformRunning(int outputID) {
        count("PerformRunning");
        super.PerformRunning(outputID);
    }

    @Override
    public void extract(int outputID) {
        count("extract");
        super.extract(outputID);
    }

    @Override
    public void fileUpload(String filename, byte[] buf) {
        count("fileUpload");
        super.fileUpload(filename, buf);
    }

    @Override
    public DirectoryType[] getDirectoryInfo() {
        count("getDirectoryInfo");
        return super.getDirectoryInfo();
    }

    @Override
    public String[][] getRows(FilePath file, int numberOfRows) throws FaultDataException {
        count("getRows");
        return super.getRows(file, numberOfRows);
    }

    @Override
    public String[] getLines(FilePath file, int numOfLines) throws FaultDataException {
        count("getLines");
        return super.getLines(file, numOfLines);
    }

    @Override
    public String[] getDefaultNextLines() throws FaultDataException {
        count("getDefaultNextLines");
        return super.getDefaultNextLines();
    }

    @Override
    public String[] getDefaultPreviousLines() throws FaultDataException {
        count("getDefaultPreviousLines");
        return super.getDefaultPreviousLines();
    }
}
