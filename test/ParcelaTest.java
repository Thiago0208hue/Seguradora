import java.math.BigDecimal;
import java.util.Calendar;
import java.util.Date;
import java.util.List;

import org.junit.*;
import models.*;
import play.test.*;

public class ParcelaTest extends UnitTest {

    private Seguro novoContrato(String anual, Date contratacao) {
        Apolice a = new Apolice();
        a.valorAnual = new BigDecimal(anual);
        Seguro s = new Seguro();
        s.dataContratacao = contratacao;
        s.apolice = a;
        s.save();
        return s;
    }

    private Date diasAtras(int dias) {
        Calendar c = Calendar.getInstance();
        c.add(Calendar.DAY_OF_MONTH, -dias);
        return c.getTime();
    }

    @Test
    public void geraDozeParcelasQueSomamOValorAnual() {
        Seguro s = novoContrato("1000.00", diasAtras(40));
        Parcela.sincronizar(s);

        List<Parcela> ps = Parcela.find("contrato = ?1 order by numero", s).fetch();
        assertEquals(12, ps.size());

        BigDecimal soma = BigDecimal.ZERO;
        for (Parcela p : ps) {
            soma = soma.add(p.valor);
            assertEquals(StatusParcela.PENDENTE, p.status);
        }
        assertEquals(0, new BigDecimal("1000.00").compareTo(soma));
        assertEquals(StatusParcela.ATRASADO, ps.get(0).situacao());
        assertEquals(StatusParcela.PENDENTE, ps.get(11).situacao());
    }

    @Test
    public void sincronizarNaoMexeEmParcelaPaga() {
        Seguro s = novoContrato("1200.00", diasAtras(1));
        Parcela.sincronizar(s);

        Parcela primeira = Parcela.find("contrato = ?1 and numero = 1", s).first();
        primeira.status = StatusParcela.PAGO;
        primeira.dataPagamento = new Date();
        primeira.save();

        s.apolice.valorAnual = new BigDecimal("2400.00");
        s.save();
        Parcela.sincronizar(s);

        List<Parcela> ps = Parcela.find("contrato = ?1 order by numero", s).fetch();
        assertEquals(12, ps.size());
        assertEquals(0, new BigDecimal("100.00").compareTo(ps.get(0).valor));
        // o que falta (2400 - 100) é dividido só entre as 11 em aberto
        assertEquals(0, new BigDecimal("209.09").compareTo(ps.get(1).valor));
        BigDecimal soma = BigDecimal.ZERO;
        for (Parcela p : ps) {
            soma = soma.add(p.valor);
        }
        assertEquals(0, new BigDecimal("2400.00").compareTo(soma));
    }
}
