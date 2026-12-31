package xmminer.xmserver.rest;

import java.nio.file.Files;
import java.util.Arrays;
import java.util.function.Function;
import java.util.function.Supplier;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.BooleanValue;
import xmminer.xmapi.DbConnectRequest;
import xmminer.xmapi.DbLoginInfo;
import xmminer.xmapi.DbQueryRequest;
import xmminer.xmapi.DbRunRequest;
import xmminer.xmapi.DbSaveRequest;
import xmminer.xmapi.DbSettings;
import xmminer.xmapi.DbTableViewRequest;
import xmminer.xmapi.HandleResponse;
import xmminer.xmapi.IntValue;
import xmminer.xmapi.NameRequest;
import xmminer.xmapi.RunStates;
import xmminer.xmapi.RunStatus;
import xmminer.xmapi.StringArrayValue;
import xmminer.xmapi.StringTableValue;
import xmminer.xmapi.StringValue;
import xmminer.xmserver.ServerText;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodedb.XMBXNodeDB;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodedb.XNodeDBException;

// DB X노드(XMBXNodeDB) 핸들 엔드포인트(SPEC-20261225-rest-db-node REQ-2~REQ-6, REQ-8, REQ-10, REQ-11, D-4, D-5).
// 레거시 호출은 exclusive이고, 실행 초기화·상태·진행·중지만 concurrent입니다. 실패는 409 DB_FAILED와 서버 문구입니다.
// 저장된 Login_info는 여기서만 읽고, 비밀번호는 어떤 응답에도 싣지 않습니다(REQ-7).
// @cc:careful DB_FAILED 문구는 응답에 그대로 나갑니다. 레거시 XNodeDBException·JavaException의 고정 문구만 넘기고,
// 요청 값이나 런타임 예외의 문구는 넘기지 않습니다.
// 던질 때는 요청 언어의 ServerText를 씁니다. 아래 영문 상수는 ServerText_En과 같아야 합니다
// (SPEC-20261231-ui-language-server D-3).
@RestController
public class DbNodeController {

    static final String HANDLES = ApiPaths.SESSIONS + "/{sid}/" + ApiPaths.DBNODES;
    static final String HANDLE = HANDLES + "/{h}";

    // 저장 값의 드라이버 이름. 서버는 이 값을 읽어 쓰지 않고 늘 Oracle로 접속합니다(oracle19c-only D-3).
    private static final String DRIVER = "oracle.jdbc.OracleDriver";
    private static final String NONE = "nonenull";
    private static final String TREE_ROW = "2";

    static final String NOT_CONNECTED = "Not connected to the database.";
    static final String NOT_CONFIGURED = "DB Extract is not configured. Open the node's Properties first.";
    static final String BAD_LOGIN_TEXT = "The URL, login ID and password must not contain '^' or a line break.";
    static final String LOGIN_NOT_SAVED = "Could not save the login information.";
    static final String SETTINGS_NOT_SAVED = "Could not write the settings file.";
    static final String EMPTY_LOGIN = "Enter the login ID and password.";
    static final String UNREADABLE_LOGIN = "Could not read the saved password. Open the node's Properties and log in again.";

    private final HandleCalls calls;
    private final LegacyFactory factory;

    public DbNodeController(HandleCalls calls, LegacyFactory factory) {
        this.calls = calls;
        this.factory = factory;
    }

    @PostMapping(HANDLES)
    public ResponseEntity<HandleResponse> open(@PathVariable("sid") String sid) {
        String h = calls.open(sid, () -> new LegacyHandles.DbNode(factory.newDbNode()));
        return ResponseEntity.status(HttpStatus.CREATED).body(new HandleResponse(h, 0));
    }

    @DeleteMapping(HANDLE)
    public ResponseEntity<Void> close(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        calls.close(sid, h, LegacyHandles.DbNode.class, x -> x.legacy.dbDisConnect());
        return ResponseEntity.noContent().build();
    }

    private <R> R exclusive(String sid, String h, Function<XMBXNodeDB, R> f) {
        return calls.exclusive(sid, h, LegacyHandles.DbNode.class, x -> f.apply(x.legacy));
    }

    private <R> R concurrent(String sid, String h, Function<LegacyHandles.DbNode, R> f) {
        return calls.concurrent(sid, h, LegacyHandles.DbNode.class, f);
    }

    private static ResponseEntity<Void> noContent() {
        return ResponseEntity.noContent().build();
    }

    // 런타임 예외(드라이버, 메타 읽기)의 문구는 버리고 고정 문구로 바꿉니다(REQ-3, REQ-6).
    private static <R> R guarded(String failure, Supplier<R> call) {
        try {
            return call.get();
        } catch (DbFailedException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new DbFailedException(failure);
        }
    }

    // 접속한 핸들에서만 부릅니다. 레거시가 null로 알리는 실패는 failure입니다.
    private <R> R query(String sid, String h, String failure, Function<XMBXNodeDB, R> f) {
        return exclusive(sid, h, node -> {
            if (!node.isConnected()) {
                throw new DbFailedException(ServerText.get("db.notConnected"));
            }
            R value = guarded(failure, () -> f.apply(node));
            if (value == null) {
                throw new DbFailedException(failure);
            }
            return value;
        });
    }

    private static void checkProject(String projectName) {
        DNodePolicy.require(projectName != null);
        ProjectNamePolicy.checkDbProject(projectName);
    }

    // ---- 접속(REQ-4, REQ-5) ----

    private static boolean plainLoginText(String value) {
        return value != null && value.indexOf('^') < 0 && value.indexOf('\n') < 0 && value.indexOf('\r') < 0;
    }

    private static void connectTo(XMBXNodeDB node, String url, String loginId, String password) {
        try {
            node.dbConnect(DRIVER, url, loginId, password);
        } catch (XNodeDBException e) {
            throw new DbFailedException(e.message);
        } catch (RuntimeException e) {
            throw new DbFailedException(ServerText.get("db.connectFailed"));
        }
    }

    // 드라이버, URL, ID, 비밀번호 네 칸을 저장 형식(버전 표시, 드라이버, URL, ID, 암호문)의 다섯 칸으로 바꿉니다
    // (SPEC-20261225-db-password-crypto REQ-1).
    private static String[] sealed(String[] plain) {
        return new String[] {LoginSecret.VERSION, plain[0], plain[1], plain[2],
            LoginSecret.encrypt(plain[3], plain[0], plain[1], plain[2])};
    }

    // 첫 칸이 버전 표시이거나 그 앞부분이면 암호문 형식입니다. 저장 줄이 어디서 잘려도 평문 네 칸으로 읽지
    // 않습니다(REQ-6). 알 수 없는 "aesgcm…" 표시도 같습니다.
    // @cc:careful 표시는 첫 칸이어야 합니다. 뒤에 두면 잘린 줄이 평문 네 칸이 되어 암호문을 비밀번호로 보냅니다.
    private static boolean marked(String[] login) {
        return LoginSecret.VERSION.startsWith(login[0]) || login[0].startsWith("aesgcm");
    }

    // CXMMetaDataSaver는 쓰기 실패를 알리지 않아 다시 읽어 확인합니다.
    // 암호화에 실패하면 아무것도 쓰지 않습니다(REQ-2).
    private static void saveLogin(XMBXNodeDB node, String project, String[] plain, boolean reset) {
        String[] login = sealed(plain);
        node.setProfile("DB_info", DRIVER, project);
        node.setProfiles("Login_info", login, project);
        if (reset) {
            for (String key : new String[] {"colList", "colType", "tabList"}) {
                node.setProfile(key, NONE, project);
            }
            node.setProfile("treeNode", TREE_ROW, project);
        }
        if (!Arrays.equals(login, node.getProfiles("Login_info", project))
                || (reset && !NONE.equals(node.getProfile("colList", project)))) {
            throw new DbFailedException(ServerText.get("db.loginNotSaved"));
        }
    }

    @PostMapping(HANDLE + "/" + ApiPaths.CONNECT)
    public ResponseEntity<Void> connect(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody DbConnectRequest req) {
        checkProject(req.projectName());
        if (!plainLoginText(req.url()) || !plainLoginText(req.loginId()) || !plainLoginText(req.password())) {
            throw new DbFailedException(ServerText.get("db.badLoginText"));
        }
        if (req.loginId().isEmpty() || req.password().isEmpty()) {
            throw new DbFailedException(ServerText.get("db.emptyLogin"));
        }
        exclusive(sid, h, node -> {
            node.dbDisConnect();
            connectTo(node, req.url(), req.loginId(), req.password());
            try {
                guarded(ServerText.get("db.loginNotSaved"), () -> {
                    saveLogin(node, req.projectName(),
                            new String[] {DRIVER, req.url(), req.loginId(), req.password()}, req.resetSettings());
                    return null;
                });
            } catch (DbFailedException e) {
                node.dbDisConnect();
                throw e;
            }
            return null;
        });
        return noContent();
    }

    private static boolean hasDbMeta(String project) {
        return Files.isRegularFile(ProjectNamePolicy.userRoot().resolve(project).resolve("meta")
                .resolve(ProjectNamePolicy.DB_META + ".meta"));
    }

    // 저장된 Login_info가 없거나, 표시 없이 네 칸보다 적으면 null입니다. 표시 없는 네 칸은 옛 평문이라 읽은
    // 김에 다섯 칸으로 바꿔 씁니다(SPEC-20261225-db-password-crypto REQ-7). 돌려주는 값은 읽은 그대로입니다.
    private static String[] storedLogin(XMBXNodeDB node, String project) {
        if (!hasDbMeta(project)) {
            return null;
        }
        String[] login = node.getProfiles("Login_info", project);
        if (login == null || login.length == 0) {
            return null;
        }
        if (marked(login)) {
            return login;
        }
        if (login.length < 4) {
            return null;
        }
        if (login.length == 4) {
            try {
                node.setProfiles("Login_info", sealed(login), project);
            } catch (RuntimeException e) {
                // 바꿔 쓰지 못해도 읽은 값으로 요청을 계속합니다(REQ-8).
            }
        }
        return login;
    }

    // 저장 칸에서 접속에 쓸 비밀번호를 꺼냅니다. 모르는 형식과 복호화 실패는 원인 없이 같은 문구입니다(REQ-5, REQ-6).
    private static String password(String[] login) {
        if (!marked(login) && login.length == 4) {
            return login[3];
        }
        if (login.length == 5 && LoginSecret.VERSION.equals(login[0])) {
            try {
                return LoginSecret.decrypt(login[4], login[1], login[2], login[3]);
            } catch (RuntimeException e) {
                throw new DbFailedException(ServerText.get("db.unreadableLogin"));
            }
        }
        throw new DbFailedException(ServerText.get("db.unreadableLogin"));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.CONNECT_SAVED)
    public ResponseEntity<Void> connectSaved(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody NameRequest req) {
        checkProject(req.name());
        exclusive(sid, h, node -> {
            node.dbDisConnect();
            String[] login = guarded(ServerText.get("db.notConfigured"), () -> storedLogin(node, req.name()));
            if (login == null) {
                throw new DbFailedException(ServerText.get("db.notConfigured"));
            }
            // 비밀번호를 먼저 꺼내야 잘린 저장값이 여기서 거절됩니다.
            String password = password(login);
            int url = marked(login) ? 2 : 1;
            connectTo(node, login[url], login[url + 1], password);
            return null;
        });
        return noContent();
    }

    @PostMapping(HANDLE + "/" + ApiPaths.DISCONNECT)
    public ResponseEntity<Void> disconnect(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        exclusive(sid, h, XMBXNodeDB::dbDisConnect);
        return noContent();
    }

    // 비밀번호 칸은 응답에 싣지 않습니다(REQ-7).
    @PostMapping(HANDLE + "/" + ApiPaths.LOGIN_INFO)
    public DbLoginInfo loginInfo(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody NameRequest req) {
        checkProject(req.name());
        return exclusive(sid, h, node -> {
            String[] login = guarded(ServerText.get("db.settingsUnreadable"), () -> storedLogin(node, req.name()));
            if (login == null) {
                return new DbLoginInfo(null, null);
            }
            // 다섯 칸보다 적은 암호문 형식은 URL이나 ID가 잘렸을 수 있어 돌려주지 않습니다.
            if (marked(login)) {
                return login.length < 5 ? new DbLoginInfo(null, null) : new DbLoginInfo(login[2], login[3]);
            }
            return new DbLoginInfo(login[1], login[2]);
        });
    }

    // ---- 조회(REQ-2, REQ-3) ----

    @PostMapping(HANDLE + "/" + ApiPaths.TABLE_NAMES)
    public StringArrayValue tableNames(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return new StringArrayValue(
                query(sid, h, ServerText.get("db.tableListFailed"), XMBXNodeDB::getTableNames));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.COLUMN_DETAILS)
    public StringArrayValue columnDetails(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody NameRequest req) {
        return new StringArrayValue(query(sid, h, ServerText.get("db.columnListFailed"), node -> {
            node.classInit();
            return node.getColumnAll(req.name());
        }));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.COLUMN_LIST)
    public StringArrayValue columnList(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody NameRequest req) {
        return new StringArrayValue(query(sid, h, ServerText.get("db.columnListFailed"), node -> {
            node.classInit();
            return node.getColumnList(req.name());
        }));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.RELATED_TABLES)
    public StringArrayValue relatedTables(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody NameRequest req) {
        return new StringArrayValue(query(sid, h, ServerText.get("db.relatedFailed"), node -> {
            node.classInit();
            return node.getFKTable(req.name());
        }));
    }

    // 레거시는 실패를 "none" 한 칸으로 알립니다.
    @PostMapping(HANDLE + "/" + ApiPaths.TABLE_VIEW)
    public StringTableValue tableView(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody DbTableViewRequest req) {
        DNodePolicy.require(req.rowSet() >= 1 && req.rowSet() <= Integer.MAX_VALUE - 20);
        return new StringTableValue(query(sid, h, ServerText.get("db.tableDataFailed"), node -> {
            node.classInit();
            String[][] rows = node.sqlGenView(null, req.table(), req.rowSet());
            return "none".equals(rows[0][0]) ? null : rows;
        }));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.TABLE_ROWS)
    public StringTableValue tableRows(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody NameRequest req) {
        return new StringTableValue(
                query(sid, h, ServerText.get("db.tableDataFailed"), node -> node.sqlQuery(req.name())));
    }

    private interface Generated<R> {
        R run() throws XNodeDBException;
    }

    private static <R> R generated(Generated<R> call) {
        try {
            return call.run();
        } catch (XNodeDBException e) {
            throw new DbFailedException(e.message);
        }
    }

    @PostMapping(HANDLE + "/" + ApiPaths.SQL)
    public StringValue sql(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody DbQueryRequest req) {
        return new StringValue(query(sid, h, ServerText.get("db.sqlFailed"),
                node -> generated(() -> node.getSql(req.columns(), req.tables()))));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.PREVIEW)
    public StringTableValue preview(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody DbQueryRequest req) {
        DNodePolicy.require(req.rowSet() >= 1 && req.rowSet() <= Integer.MAX_VALUE - 20);
        return new StringTableValue(query(sid, h, ServerText.get("db.previewFailed"),
                node -> generated(() -> node.sqlGenPreview(req.columns(), req.tables(), req.rowSet()))));
    }

    // ---- 설정(REQ-8, REQ-9) ----

    private static String[] list(XMBXNodeDB node, String key, String project) {
        String[] values = node.getProfiles(key, project);
        if (values == null || (values.length == 1 && NONE.equals(values[0]))) {
            return new String[0];
        }
        return values;
    }

    @PostMapping(HANDLE + "/" + ApiPaths.SETTINGS)
    public DbSettings settings(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody NameRequest req) {
        String project = req.name();
        checkProject(project);
        String failure = ServerText.get("db.settingsUnreadable");
        return exclusive(sid, h, node -> guarded(failure, () -> {
            if (!hasDbMeta(project)) {
                throw new DbFailedException(failure);
            }
            return new DbSettings(list(node, "colList", project), list(node, "colType", project),
                    list(node, "tabList", project));
        }));
    }

    private static boolean saved(XMBXNodeDB node, String key, String[] values, String project) {
        return Arrays.equals(values, node.getProfiles(key, project));
    }

    // 열이 있으면 arc 메타를 먼저 만들고, 그것이 성공해야 설정을 씁니다. 쓴 값은 다시 읽어 확인합니다.
    private static void saveSettings(XMBXNodeDB node, DbSaveRequest req) {
        String project = req.projectName();
        boolean empty = req.columns().length == 0;
        if (!empty) {
            if (!node.isConnected()) {
                throw new DbFailedException(ServerText.get("db.notConnected"));
            }
            generated(() -> node.MetaDataCreate(req.columns(), req.tables(), req.types(), req.index(), project));
        }
        String[] none = {NONE};
        String[] columns = empty ? none : req.columns();
        String[] types = empty ? none : req.types();
        String[] tables = empty || req.tables().length == 0 ? none : req.tables();
        String count = empty ? NONE : String.valueOf(req.columns().length);
        String treeRow = String.valueOf(req.treeRow());
        node.setProfiles("colList", columns, project);
        node.setProfile("colnum", count, project);
        node.setProfiles("colType", types, project);
        node.setProfiles("tabList", tables, project);
        node.setProfile("treeNode", treeRow, project);
        if (!saved(node, "colList", columns, project) || !saved(node, "colType", types, project)
                || !saved(node, "tabList", tables, project) || !count.equals(node.getProfile("colnum", project))
                || !treeRow.equals(node.getProfile("treeNode", project))) {
            throw new DbFailedException(ServerText.get("db.settingsNotSaved"));
        }
    }

    @PostMapping(HANDLE + "/" + ApiPaths.SAVE_SETTINGS)
    public ResponseEntity<Void> save(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody DbSaveRequest req) {
        checkProject(req.projectName());
        DNodePolicy.require(req.columns() != null && req.types() != null && req.tables() != null
                && req.index() >= 0);
        exclusive(sid, h, node -> guarded(ServerText.get("db.settingsNotSaved"), () -> {
            saveSettings(node, req);
            return null;
        }));
        return noContent();
    }

    // ---- 실행(REQ-10, REQ-11) ----

    // run과 따로 불러, 실행 요청보다 먼저 누른 중지가 남게 합니다. 실행 중이면 그 실행의 중지 표시를 지우지 않습니다.
    @PostMapping(HANDLE + "/" + ApiPaths.INITIALIZE_RUNNING)
    public ResponseEntity<Void> initializeRunning(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        concurrent(sid, h, x -> {
            if (RunStates.RUNNING.equals(x.run.status(false).state())) {
                throw new RunActiveException();
            }
            x.legacy.InitRunning();
            x.run.reset();
            return null;
        });
        return noContent();
    }

    // 202로 바로 돌아옵니다. 접속은 실행이 끝나면 닫습니다(D-4).
    @PostMapping(HANDLE + "/" + ApiPaths.RUN)
    public ResponseEntity<RunStatus> run(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody DbRunRequest req) {
        checkProject(req.projectName());
        DNodePolicy.require(req.index() >= 0);
        ProjectNamePolicy.check(req.projectName(), "arc" + req.index());
        calls.startRun(sid, h, LegacyHandles.DbNode.class, x -> x.run, x -> {
            if (!x.legacy.isConnected()) {
                throw new DbFailedException(ServerText.get("db.notConnected"));
            }
        }, x -> {
            try {
                return x.legacy.Run(req.index(), ProjectNamePolicy.userPath() + req.projectName() + "/",
                        req.projectName());
            } finally {
                x.legacy.dbDisConnect();
            }
        });
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(runStatus(sid, h));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.RUN_STATUS)
    public RunStatus runStatus(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return concurrent(sid, h, x -> x.run.status(x.legacy.IsRunning()));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.RUN_ERROR)
    public StringValue runError(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return new StringValue(concurrent(sid, h, x -> x.legacy.GetRunError()));
    }

    // false면 이미 파일을 바꾸기 시작해 중지를 받지 않았습니다.
    @PostMapping(HANDLE + "/" + ApiPaths.STOP_RUNNING)
    public BooleanValue stopRunning(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return new BooleanValue(concurrent(sid, h, x -> x.legacy.StopRunning()));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.PB_MIN)
    public IntValue pbMin(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return new IntValue(concurrent(sid, h, x -> x.legacy.GetPBMin()));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.PB_MAX)
    public IntValue pbMax(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return new IntValue(concurrent(sid, h, x -> x.legacy.GetPBMax()));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.PB_VALUE)
    public IntValue pbValue(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return new IntValue(concurrent(sid, h, x -> x.legacy.GetPBValue()));
    }
}
