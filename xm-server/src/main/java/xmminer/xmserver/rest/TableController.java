package xmminer.xmserver.rest;

import org.springframework.web.bind.annotation.RestController;

// 표(XMBCORBATable) 핸들 엔드포인트(SPEC-20261223-rest-table-vnode REQ-3, REQ-5, REQ-12, D-5, D-11).
@RestController
public class TableController {

    private final HandleCalls calls;
    private final LegacyFactory factory;

    public TableController(HandleCalls calls, LegacyFactory factory) {
        this.calls = calls;
        this.factory = factory;
    }
}
