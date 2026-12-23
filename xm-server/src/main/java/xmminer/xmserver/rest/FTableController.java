package xmminer.xmserver.rest;

import org.springframework.web.bind.annotation.RestController;

// F표(XMBCORBAFTable) 핸들 엔드포인트(SPEC-20261223-rest-table-vnode REQ-3, REQ-5, REQ-7, D-5).
@RestController
public class FTableController {

    private final HandleCalls calls;
    private final LegacyFactory factory;

    public FTableController(HandleCalls calls, LegacyFactory factory) {
        this.calls = calls;
        this.factory = factory;
    }
}
