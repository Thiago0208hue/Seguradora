package models;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Calendar;
import java.util.Date;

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
	 * mais 12 a cada renovação) ou, se já existirem, atualiza valor e
	 * vencimento das que ainda não foram pagas. Parcelas pagas nunca mudam.
	 * A parcela 1 vence na contratação; a última de cada ano absorve o centavo
	 * de arredondamento.
	 * O contrato precisa estar salvo e com a apólice calculada.
	 */
	public static void sincronizar(Seguro contrato) {
		BigDecimal anual = contrato.apolice.valorAnual;
		BigDecimal mensal = anual.divide(new BigDecimal(TOTAL), 2, RoundingMode.HALF_UP);
		BigDecimal ultima = anual.subtract(mensal.multiply(new BigDecimal(TOTAL - 1)));

		int total = TOTAL * (1 + contrato.renovacoes);
		for (int n = 1; n <= total; n++) {
			Parcela p = Parcela.find("contrato = ?1 and numero = ?2", contrato, n).first();
			if (p == null) {
				p = new Parcela();
				p.contrato = contrato;
				p.numero = n;
			} else if (p.status == StatusParcela.PAGO) {
				continue;
			}
			Calendar venc = Calendar.getInstance();
			venc.setTime(contrato.dataContratacao);
			venc.add(Calendar.MONTH, n - 1);
			p.vencimento = venc.getTime();
			p.valor = (n % TOTAL == 0) ? ultima : mensal;
			p.save();
		}
	}
}
