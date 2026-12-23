package xmminer.xmserver.xmgraph.xmxnode.xmxnodedb;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Driver;
import java.sql.DriverManager;

import org.junit.jupiter.api.Test;

// SPEC-20261223-oracle19c-only AC-1
// 런타임 클래스패스의 ojdbc17이 DriverManager에 등록되는지 봅니다. getDriver는 URL만 보고 접속하지 않습니다.
class OracleDriverRegistrationTest {

    @Test
    void oracleThinUrlFindsRegisteredOracleDriver() throws Exception {
        Driver driver = DriverManager.getDriver("jdbc:oracle:thin:@//127.0.0.1:1521/X");
        String name = driver.getClass().getName();
        assertTrue(name.startsWith("oracle.jdbc."), name);
    }
}
