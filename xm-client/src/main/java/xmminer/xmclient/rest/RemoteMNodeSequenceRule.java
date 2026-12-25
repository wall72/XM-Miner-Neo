package xmminer.xmclient.rest;

import xmminer.xmapi.ApiPaths;

// XMBMNodeSequenceRule의 REST 프록시(SPEC-20261225-rest-mnode-rules REQ-1, REQ-12).
public final class RemoteMNodeSequenceRule extends RemoteRuleNode {

    public RemoteMNodeSequenceRule() {
        super(ApiPaths.SEQUENCERULES, "_seq_par");
    }
}
