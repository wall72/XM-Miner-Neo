package xmminer.xmserver.rest;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

import org.springframework.context.annotation.Primary;

import xmminer.xmserver.xmgraph.XMBDialogVNode;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XMBXNodeFile;
import xmminer.xmserver.xmlib.XMBCORBAFTable;
import xmminer.xmserver.xmlib.XMBCORBATable;

// 테스트 전용 레거시 객체 공급자(SPEC-20261223-rest-table-vnode AC-2, AC-3, AC-4).
// @Component가 아니라서 컴포넌트 스캔에 잡히지 않고, XmServer.start의 추가 소스로 넣을 때만 쓰입니다.
// 만든 객체 수를 세고, 테스트가 정한 공급자가 있으면 그 객체를 돌려줍니다(없으면 실제 레거시 객체).
@Primary
public class TestLegacyFactory extends LegacyFactory {

    static final AtomicInteger CREATED = new AtomicInteger();

    static volatile Supplier<XMBCORBATable> tables;
    static volatile Supplier<XMBCORBAFTable> fTables;
    static volatile Supplier<XMBDialogVNode> vNodes;
    // 파일 X노드(SPEC-20261224-rest-file-xnode AC-1~AC-4).
    static volatile Supplier<XMBXNodeFile> xNodeFiles;

    static void reset() {
        CREATED.set(0);
        tables = null;
        fTables = null;
        vNodes = null;
        xNodeFiles = null;
    }

    @Override
    public XMBXNodeFile newXNodeFile() {
        CREATED.incrementAndGet();
        Supplier<XMBXNodeFile> s = xNodeFiles;
        return s == null ? super.newXNodeFile() : s.get();
    }

    @Override
    public XMBCORBATable newTable() {
        CREATED.incrementAndGet();
        Supplier<XMBCORBATable> s = tables;
        return s == null ? super.newTable() : s.get();
    }

    @Override
    public XMBCORBAFTable newFTable() {
        CREATED.incrementAndGet();
        Supplier<XMBCORBAFTable> s = fTables;
        return s == null ? super.newFTable() : s.get();
    }

    @Override
    public XMBDialogVNode newVNode() {
        CREATED.incrementAndGet();
        Supplier<XMBDialogVNode> s = vNodes;
        return s == null ? super.newVNode() : s.get();
    }
}
