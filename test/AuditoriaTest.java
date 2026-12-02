import org.junit.*;
import models.*;
import play.test.*;

public class AuditoriaTest extends UnitTest {

    @Test
    public void registraOperadorAcaoEEntidade() {
        Login l = new Login();
        l.login = "auditor_teste";
        l.senha = "Senha1234";
        l.perfil = "ADMIN";
        l.nome = "Auditor";
        l.save();

        Auditoria.registrar(l, AcaoAuditoria.CRIAR, "Seguro", 7L);

        Auditoria a = Auditoria.find("operador = ?1", l).first();
        assertNotNull(a);
        assertEquals(AcaoAuditoria.CRIAR, a.acao);
        assertEquals("Seguro", a.entidade);
        assertEquals(Long.valueOf(7), a.entidadeId);
        assertNotNull(a.dataHora);
    }
}
