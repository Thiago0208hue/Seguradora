import java.math.BigDecimal;
import java.util.Calendar;
import java.util.Date;
import java.util.List;

import org.junit.*;
import models.*;
import play.test.*;

public class FinanceiroRegrasTest extends UnitTest {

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

    private Parcela parcela(Seguro s, int n) {
        return Parcela.find("contrato = ?1 and numero = ?2", s, n).first();
    }

    private void pagar(Parcela p, Date quando) {
        p.status = StatusParcela.PAGO;
        p.dataPagamento = quando;
        p.save();
    }

    @Test
    public void mudarValorRedistribuiSoEntreAsParcelasEmAberto() {
        Seguro s = novoContrato(1);
        pagar(parcela(s, 1), new Date());
        pagar(parcela(s, 2), new Date());

        s.apolice.valorAnual = new BigDecimal("2400.00");
        s.save();
        Parcela.sincronizar(s);

        BigDecimal soma = BigDecimal.ZERO;
        List<Parcela> ps = Parcela.find("contrato = ?1 order by numero", s).fetch();
        for (Parcela p : ps) {
            soma = soma.add(p.valor);
        }
        assertEquals(0, new BigDecimal("2400.00").compareTo(soma));
        assertEquals(0, new BigDecimal("100.00").compareTo(ps.get(0).valor));
        assertEquals(0, new BigDecimal("220.00").compareTo(ps.get(2).valor));
    }

    @Test
    public void naoPermiteMudarDataDepoisDePagar() {
        Seguro s = novoContrato(1);
        assertFalse(Parcela.dataContratacaoConflita(s));

        pagar(parcela(s, 1), new Date());
        assertFalse(Parcela.dataContratacaoConflita(s));

        Calendar c = Calendar.getInstance();
        c.setTime(s.dataContratacao);
        c.add(Calendar.DAY_OF_MONTH, -3);
        s.dataContratacao = c.getTime();
        assertTrue(Parcela.dataContratacaoConflita(s));
    }

    @Test
    public void proximaPendenteEhAMenorEmAberto() {
        Seguro s = novoContrato(1);
        assertEquals(Integer.valueOf(1), Integer.valueOf(Parcela.proximaPendente(s).numero));
        pagar(parcela(s, 1), new Date());
        assertEquals(Integer.valueOf(2), Integer.valueOf(Parcela.proximaPendente(s).numero));
    }

    @Test
    public void primeiraParcelaVencidaSemPagamentoDeixaAGarantiaSemEfeito() {
        Seguro s = novoContrato(10);
        assertEquals("SEM_EFEITO", s.situacaoCobertura());
        pagar(parcela(s, 1), new Date());
        assertEquals("EM_VIGOR", s.situacaoCobertura());
    }

    @Test
    public void atrasoMaiorQue15DiasSuspendeEMaiorQue45Cancela() {
        Seguro suspenso = novoContrato(50);
        pagar(parcela(suspenso, 1), diasAtras(50));
        assertEquals("SUSPENSA", suspenso.situacaoCobertura());

        Seguro cancelado = novoContrato(100);
        pagar(parcela(cancelado, 1), diasAtras(100));
        assertEquals("CANCELADA", cancelado.situacaoCobertura());

        // numa data em que o atraso ainda era curto, a garantia valia
        assertEquals("EM_VIGOR", cancelado.situacaoCoberturaEm(diasAtras(60)));
    }

    @Test
    public void pagarAParcelaAtrasadaRestauraAGarantia() {
        Seguro s = novoContrato(50);
        pagar(parcela(s, 1), diasAtras(50));
        assertEquals("SUSPENSA", s.situacaoCobertura());
        pagar(parcela(s, 2), new Date());
        assertEquals("EM_VIGOR", s.situacaoCobertura());
    }
}
