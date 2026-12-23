package xmminer.xmserver.rest;

import org.springframework.web.bind.annotation.RestController;

// V노드(XMBDialogVNode) 핸들 엔드포인트(SPEC-20261223-rest-table-vnode REQ-3, REQ-5, REQ-7, D-5).
@RestController
public class VNodeController {

    private final HandleCalls calls;
    private final LegacyFactory factory;

    public VNodeController(HandleCalls calls, LegacyFactory factory) {
        this.calls = calls;
        this.factory = factory;
    }
}
