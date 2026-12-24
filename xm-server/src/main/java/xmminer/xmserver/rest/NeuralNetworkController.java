package xmminer.xmserver.rest;

import java.util.function.Consumer;
import java.util.function.Function;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.FloatValue;
import xmminer.xmapi.HandleResponse;
import xmminer.xmapi.IntValue;
import xmminer.xmapi.MetaKeyRequest;
import xmminer.xmapi.MetaValueRequest;
import xmminer.xmapi.MetaValuesRequest;
import xmminer.xmapi.NameRequest;
import xmminer.xmapi.ProjectArcRequest;
import xmminer.xmapi.RunStatus;
import xmminer.xmapi.SchemaRequest;
import xmminer.xmapi.StringValue;
import xmminer.xmserver.xmgraph.xmmnode.xmmnodeneuralnetwork.XMBMNodeNeuralNetwork;

// 신경망 모델 노드(XMBMNodeNeuralNetwork) 핸들 엔드포인트(SPEC-20261224-rest-mnode-neural REQ-1~REQ-9).
// 메타 읽기·쓰기·스키마·실행 이름은 exclusive입니다. 이름과 값은 레거시를 부르기 전에 검사합니다.
@RestController
public class NeuralNetworkController {

    static final String HANDLES = ApiPaths.SESSIONS + "/{sid}/" + ApiPaths.NEURALNETWORKS;
    static final String HANDLE = HANDLES + "/{h}";

    private final HandleCalls calls;
    private final LegacyFactory factory;

    public NeuralNetworkController(HandleCalls calls, LegacyFactory factory) {
        this.calls = calls;
        this.factory = factory;
    }

    @PostMapping(HANDLES)
    public ResponseEntity<HandleResponse> open(@PathVariable("sid") String sid) {
        String h = calls.open(sid, () -> new LegacyHandles.NeuralNetwork(factory.newNeuralNetwork()));
        return ResponseEntity.status(HttpStatus.CREATED).body(new HandleResponse(h, 0));
    }

    private <R> R exclusive(String sid, String h, Function<LegacyHandles.NeuralNetwork, R> f) {
        return calls.exclusive(sid, h, LegacyHandles.NeuralNetwork.class, f);
    }

    private <R> R concurrent(String sid, String h, Function<LegacyHandles.NeuralNetwork, R> f) {
        return calls.concurrent(sid, h, LegacyHandles.NeuralNetwork.class, f);
    }

    private ResponseEntity<Void> apply(String sid, String h, Consumer<XMBMNodeNeuralNetwork> call) {
        exclusive(sid, h, x -> {
            call.accept(x.legacy);
            return null;
        });
        return ResponseEntity.noContent().build();
    }

    @PostMapping(HANDLE + "/" + ApiPaths.PROFILE)
    public StringValue profile(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody MetaKeyRequest req) {
        ProjectNamePolicy.check(req.projectName(), req.metaFile());
        // 키는 열 이름이기도 합니다. 읽기는 아무것도 쓰지 않으므로 null만 막습니다(키 규칙은 쓰기에만, REQ-6).
        DNodePolicy.require(req.key() != null);
        return new StringValue(exclusive(sid, h,
                x -> x.legacy.getProfile(req.projectName(), req.metaFile(), req.key())));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.SET_PROFILE)
    public ResponseEntity<Void> setProfile(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody MetaValueRequest req) {
        ProjectNamePolicy.check(req.projectName(), req.metaFile());
        ModelPolicy.checkKey(req.key());
        ModelPolicy.checkValue(req.projectName(), req.key(), req.value());
        String value = ModelPolicy.PROJECT_PATH.equals(req.key()) ? ProjectNamePolicy.userPath() : req.value();
        return apply(sid, h, legacy -> legacy.setProfile(req.projectName(), req.metaFile(), req.key(), value));
    }

    // 프로젝트 경로는 레거시 setProfile만 서버 값으로 바꾸므로, 목록으로 와도 값 하나를 그쪽으로 씁니다(REQ-5).
    @PostMapping(HANDLE + "/" + ApiPaths.SET_PROFILES)
    public ResponseEntity<Void> setProfiles(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody MetaValuesRequest req) {
        ProjectNamePolicy.check(req.projectName(), req.metaFile());
        ModelPolicy.checkKey(req.key());
        String[] values = req.values();
        DNodePolicy.require(values != null && values.length > 0);
        for (String value : values) {
            ModelPolicy.checkValue(req.projectName(), req.key(), value);
        }
        if (ModelPolicy.PROJECT_PATH.equals(req.key())) {
            return apply(sid, h, legacy -> legacy.setProfile(req.projectName(), req.metaFile(), req.key(),
                    ProjectNamePolicy.userPath()));
        }
        return apply(sid, h, legacy -> legacy.setProfiles(req.projectName(), req.metaFile(), req.key(), values));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.SET_SCHEMA)
    public ResponseEntity<Void> setSchema(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody SchemaRequest req) {
        ProjectNamePolicy.check(req.projectName(), req.parameterFile());
        return apply(sid, h, legacy -> {
            ModelPolicy.checkSchema(req.projectName(), req.parameterFile());
            legacy.setSchema(req.projectName(), req.parameterFile());
        });
    }

    // 프로젝트를 아직 모르므로 한 경로 조각인지만 봅니다. 실제 경로는 실행 전에 다시 봅니다.
    @PostMapping(HANDLE + "/" + ApiPaths.PARAMETER_FILE_NAME)
    public ResponseEntity<Void> parameterFileName(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody NameRequest req) {
        if (!ProjectNamePolicy.isSegment(req.name())) {
            throw new InvalidNameException();
        }
        return apply(sid, h, legacy -> legacy.setParameterFileName(req.name()));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.PROJECT_NAME)
    public ResponseEntity<Void> projectName(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody ProjectArcRequest req) {
        ProjectNamePolicy.check(req.projectName(), req.nextArc());
        return apply(sid, h, legacy -> legacy.setProjectName(req.projectName(), req.nextArc()));
    }

    // 202로 바로 돌아오고 작업 스레드가 exclusive 잠금을 잡은 채 저장 값을 검사하고, 지난 실행의 오차·진행 값을 지우고
    // 진행 범위를 갱신한 뒤 Run을 부릅니다(REQ-7, REQ-8).
    @PostMapping(HANDLE + "/" + ApiPaths.RUN)
    public ResponseEntity<RunStatus> run(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        calls.startRun(sid, h, LegacyHandles.NeuralNetwork.class, x -> x.run, x -> {
            ModelPolicy.checkRun(x.legacy.getProjectName(), x.legacy.getParameterFileName());
            x.legacy.setTSSValue(0);
            x.legacy.SetPBvalue(0);
            x.legacy.GetPBMin();
            x.legacy.GetPBMax();
            return x.legacy.Run();
        });
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(runStatus(sid, h));
    }

    // 진행 값·상태·중지는 잠금 없이 처리합니다(REQ-7).
    @PostMapping(HANDLE + "/" + ApiPaths.RUN_STATUS)
    public RunStatus runStatus(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return concurrent(sid, h, x -> x.run.status(x.legacy.IsRunning()));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.STOP_RUNNING)
    public ResponseEntity<Void> stopRunning(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        concurrent(sid, h, x -> {
            x.legacy.StopRunning();
            return null;
        });
        return ResponseEntity.noContent().build();
    }

    @PostMapping(HANDLE + "/" + ApiPaths.PB_MIN)
    public IntValue pbMin(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return new IntValue(concurrent(sid, h, x -> x.legacy.GetPBMin()));
    }

    // 레거시가 매개변수 메타를 읽으므로 실행 전에도 이름을 검사합니다.
    @PostMapping(HANDLE + "/" + ApiPaths.PB_MAX)
    public IntValue pbMax(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return new IntValue(concurrent(sid, h, x -> {
            ProjectNamePolicy.check(x.legacy.getProjectName(), x.legacy.getParameterFileName());
            return x.legacy.GetPBMax();
        }));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.PB_VALUE)
    public IntValue pbValue(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return new IntValue(concurrent(sid, h, x -> x.legacy.GetPBValue()));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.TSS_VALUE)
    public FloatValue tssValue(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return new FloatValue(concurrent(sid, h, x -> x.legacy.GetTSSValue()));
    }
}
