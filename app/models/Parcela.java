package models;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Calendar;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import javax.persistence.Entity;
import javax.persistence.EnumType;
import javax.persistence.Enumerated;
import javax.persistence.ManyToOne;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;

import play.db.jpa.Model;

@Entity
public class Parcela extends Model {

	public static final int TOTAL = 12;

	@ManyToOne(optional = false)
	public Seguro contrato;

	public int numero;

	@Temporal(TemporalType.DATE)
	public Date vencimento;

	public BigDecimal valor;

	@Enumerated(EnumType.STRING)
	public StatusParcela status;

	@Temporal(TemporalType.TIMESTAMP)
	public Date dataPagamento;

	public Parcela() {
		this.status = StatusParcela.PENDENTE;
	}

	// Situação para exibir e somar: pendente com vencimento passado vira ATRASADO.
	public StatusParcela situacao() {
		if (status == StatusParcela.PENDENTE && vencimento.before(inicioDeHoje())) {
			return StatusParcela.ATRASADO;
		}
		return status;
	}

	public String rotulo() {
		// o total cresce 12 a cada renovação (13/24, 25/36...)
		return numero + "/" + (TOTAL * (1 + contrato.renovacoes));
	}

	private static Date inicioDeHoje() {
		Calendar c = Calendar.getInstance();
		c.set(Calendar.HOUR_OF_DAY, 0);
		c.set(Calendar.MINUTE, 0);
		c.set(Calendar.SECOND, 0);
		c.set(Calendar.MILLISECOND, 0);
		return c.getTime();
	}

	/**
	 * Cria as parcelas do contrato (12 por ano de vigência: 12 no contrato novo,
	 * mais 12 a cada renovação) ou, se já existirem, atualiza as que ainda não
	 * foram pagas. Parcelas pagas nunca mudam. Em cada ano, o valor anual menos o
	 * que já foi pago é dividido só entre as parcelas em aberto (a última absorve
	 * o centavo de arredondamento), sem refazer as pagas.
	 * A parcela 1 vence na contratação. O contrato precisa estar salvo e com a
	 * apólice calculada.
	 */
	public static void sincronizar(Seguro contrato) {
		BigDecimal anual = contrato.apolice.valorAnual;
		int ciclos = 1 + contrato.renovacoes;

		for (int c = 0; c < ciclos; c++) {
			List<Parcela> ciclo = new ArrayList<Parcela>();
			BigDecimal pago = BigDecimal.ZERO;
			List<Parcela> abertas = new ArrayList<Parcela>();

			for (int i = 1; i <= TOTAL; i++) {
				int n = c * TOTAL + i;
				Parcela p = Parcela.find("contrato = ?1 and numero = ?2", contrato, n).first();
				if (p == null) {
					p = new Parcela();
					p.contrato = contrato;
					p.numero = n;
				}
				ciclo.add(p);
				if (p.status == StatusParcela.PAGO) {
					pago = pago.add(p.valor);
				} else {
					p.vencimento = vencimentoPara(contrato, n);
					abertas.add(p);
				}
			}

			if (!abertas.isEmpty()) {
				BigDecimal restante = anual.subtract(pago);
				if (restante.signum() < 0) {
					restante = BigDecimal.ZERO; // já pagou mais do que o novo valor anual
				}
				BigDecimal parte = restante.divide(new BigDecimal(abertas.size()), 2, RoundingMode.HALF_UP);
				BigDecimal acumulado = BigDecimal.ZERO;
				for (int k = 0; k < abertas.size(); k++) {
					boolean ultima = (k == abertas.size() - 1);
					abertas.get(k).valor = ultima ? restante.subtract(acumulado) : parte;
					acumulado = acumulado.add(parte);
				}
			}
			for (Parcela p : abertas) {
				p.save();
			}
		}
	}

	// Vencimento da parcela n: contratação + (n-1) meses.
	private static Date vencimentoPara(Seguro contrato, int numero) {
		Calendar venc = Calendar.getInstance();
		venc.setTime(contrato.dataContratacao);
		venc.add(Calendar.MONTH, numero - 1);
		return venc.getTime();
	}

	/**
	 * true se a data de contratação do contrato não bate mais com o vencimento de
	 * alguma parcela já paga (ou seja, alguém tentou mudar a data depois de pagar).
	 */
	public static boolean dataContratacaoConflita(Seguro contrato) {
		List<Parcela> pagas = Parcela.find("contrato = ?1 and status = ?2", contrato, StatusParcela.PAGO).fetch();
		for (Parcela p : pagas) {
			long esperado = inicioDoDia(vencimentoPara(contrato, p.numero)).getTime();
			if (esperado != inicioDoDia(p.vencimento).getTime()) {
				return true;
			}
		}
		return false;
	}

	// A parcela em aberto de menor número: o pagamento é feito em ordem.
	public static Parcela proximaPendente(Seguro contrato) {
		return Parcela.find("contrato = ?1 and status = ?2 order by numero", contrato, StatusParcela.PENDENTE).first();
	}

	private static Date inicioDoDia(Date d) {
		Calendar c = Calendar.getInstance();
		c.setTime(d);
		c.set(Calendar.HOUR_OF_DAY, 0);
		c.set(Calendar.MINUTE, 0);
		c.set(Calendar.SECOND, 0);
		c.set(Calendar.MILLISECOND, 0);
		return c.getTime();
	}
}
