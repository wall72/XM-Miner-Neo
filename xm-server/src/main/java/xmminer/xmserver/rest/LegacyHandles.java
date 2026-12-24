package xmminer.xmserver.rest;

import xmminer.xmserver.xmgraph.XMBDialogVNode;
import xmminer.xmserver.xmlib.XMBCORBAFTable;
import xmminer.xmserver.xmlib.XMBCORBATable;

// 레지스트리에 넣는 핸들 종류별 값(SPEC-20261223-rest-table-vnode REQ-5, REQ-6, REQ-7).
// 종류는 이 클래스로 가립니다. 다른 종류의 핸들 ID로 부르면 404입니다.
final class LegacyHandles {

    private LegacyHandles() {
    }

    static final class Table {
        final XMBCORBATable legacy;

        Table(XMBCORBATable legacy) {
            this.legacy = legacy;
        }
    }

    static final class FTable {
        final XMBCORBAFTable legacy;
        final RunSlot run = new RunSlot();

        FTable(XMBCORBAFTable legacy) {
            this.legacy = legacy;
        }
    }

    static final class VNode {
        final XMBDialogVNode legacy;
        final RunSlot run = new RunSlot();

        VNode(XMBDialogVNode legacy) {
            this.legacy = legacy;
        }
    }
}
