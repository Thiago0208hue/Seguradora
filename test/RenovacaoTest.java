import java.math.BigDecimal;
import java.util.Calendar;
import java.util.Date;
import java.util.List;

import org.junit.*;
import models.*;
import play.test.*;

public class RenovacaoTest extends UnitTest {

    @Before
    public void limpar() {
        Fixtures.deleteDatabase();
    }

    private Date diasAtras(int dias) {
        Calendar c = Calendar.getInstance();
        c.add(Calendar.DAY_OF_MONTH, -dias);
        return c.getTime();
    }

    private Seguro novoContrato(int diasDesdeContratacao) {
        Apolice a = new Apolice();
        a.valorAnual = new BigDecimal("1200.00");
        Seguro s = new Seguro();
        s.dataContratacao = diasAtras(diasDesdeContratacao);
        s.apolice = a;
        s.definirVigencia();
        s.save();
        Parcela.sincronizar(s);
        return s;
    }

    private void pagarTudo(Seguro s) {
        List<Parcela> ps = Parcela.find("contrato = ?1", s).fetch();
        for (Parcela p : ps) {
            p.status = StatusParcela.PAGO;
            p.dataPagamento = new Date();
            p.save();
        }
    }

    @Test
    public void situacaoDaVigenciaSegueAJanelaDe30Dias() {
        assertEquals("VIGENTE", novoContrato(10).situacaoVigencia());
        assertEquals("A_VENCER", novoContrato(340).situacaoVigencia());
        assertEquals("VENCIDA", novoContrato(400).situacaoVigencia());
    }

    @Test
    public void naoRenovaForaDaJanela() {
        Seguro s = novoContrato(10);
        assertNotNull(s.motivoQueImpedeRenovar());
    }

    @Test
    public void naoRenovaComParcelaEmAtraso() {
        Seguro s = novoContrato(340);
        assertTrue(s.parcelasEmAtraso() > 0);
        String motivo = s.motivoQueImpedeRenovar();
        assertNotNull(motivo);
        assertTrue(motivo.contains("atraso"));
    }

    @Test
    public void renovacaoSomaUmAnoEDozeParcelas() {
        Seguro s = novoContrato(340);
        pagarTudo(s);
        assertNull(s.motivoQueImpedeRenovar());

        Calendar fimAntes = Calendar.getInstance();
        fimAntes.setTime(s.dataFim);

        s.renovar();
        s.save();
        Parcela.sincronizar(s);

        assertEquals(1, s.renovacoes);
        Calendar fimDepois = Calendar.getInstance();
        fimDepois.setTime(s.dataFim);
        assertEquals(fimAntes.get(Calendar.YEAR) + 1, fimDepois.get(Calendar.YEAR));

        List<Parcela> ps = Parcela.find("contrato = ?1 order by numero", s).fetch();
        assertEquals(24, ps.size());
        assertEquals("13/24", ps.get(12).rotulo());
        // as 12 primeiras continuam pagas; as novas começam pendentes
        assertEquals(StatusParcela.PAGO, ps.get(0).status);
        assertEquals(StatusParcela.PENDENTE, ps.get(12).status);

        BigDecimal soma = BigDecimal.ZERO;
        for (int i = 12; i < 24; i++) {
            soma = soma.add(ps.get(i).valor);
        }
        assertEquals(0, new BigDecimal("1200.00").compareTo(soma));
    }

    @Test
    public void editarContratoNaoPerdeAsRenovacoes() {
        Seguro s = novoContrato(340);
        pagarTudo(s);
        s.renovar();
        s.save();
        Parcela.sincronizar(s);

        s.definirVigencia();
        Calendar fim = Calendar.getInstance();
        fim.setTime(s.dataFim);
        Calendar contratacao = Calendar.getInstance();
        contratacao.setTime(s.dataContratacao);
        assertEquals(contratacao.get(Calendar.YEAR) + 2, fim.get(Calendar.YEAR));
    }
}
