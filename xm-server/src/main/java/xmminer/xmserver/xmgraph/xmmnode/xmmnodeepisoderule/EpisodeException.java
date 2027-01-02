package xmminer.xmserver.xmgraph.xmmnode.xmmnodeepisoderule;

// 실행을 끝내는 이유입니다. result는 EpisodeCodes의 RESULT_* 값이고, 입력의 값은 싣지 않습니다.
final class EpisodeException extends Exception {

    private static final long serialVersionUID = 1L;

    final int result;

    EpisodeException(int result) {
        super("result " + result);
        this.result = result;
    }
}
