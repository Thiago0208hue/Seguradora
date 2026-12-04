package models;

import java.math.BigDecimal;
import java.util.Calendar;
import java.util.Date;
import java.util.List;

import javax.persistence.CascadeType;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.EnumType;
import javax.persistence.Enumerated;
import javax.persistence.ManyToOne;
import javax.persistence.OneToOne;

import play.data.binding.As;
import play.data.binding.NoBinding;
import play.data.validation.Check;
import play.data.validation.CheckWith;
import play.data.validation.Required;
import play.db.jpa.Model;

@Entity
public class Seguro extends Model {

	@Enumerated(EnumType.STRING)
	@Required(message = "Informe a cobertura do seguro.")
	public Cobertura cobertura;

	@As("dd/MM/yyyy")
	@Required(message = "Informe a data de contratação.")
	@CheckWith(value = DataContratacaoNaoFuturaCheck.class, message = "A data de contratação não pode ser futura.")
	public Date dataContratacao;

	public static class DataContratacaoNaoFuturaCheck extends Check {
		@Override
		public boolean isSatisfied(Object objetoValidado, Object valor) {
			if (valor == null) {
				return true;
			}

			Calendar dataContratacao = Calendar.getInstance();
			dataContratacao.setTime((Date) valor);
			dataContratacao.set(Calendar.HOUR_OF_DAY, 0);
			dataContratacao.set(Calendar.MINUTE, 0);
			dataContratacao.set(Calendar.SECOND, 0);
			dataContratacao.set(Calendar.MILLISECOND, 0);

			Calendar hoje = Calendar.getInstance();
			hoje.set(Calendar.HOUR_OF_DAY, 0);
			hoje.set(Calendar.MINUTE, 0);
			hoje.set(Calendar.SECOND, 0);
			hoje.set(Calendar.MILLISECOND, 0);

			return !dataContratacao.after(hoje);
		}
	}

	@ManyToOne
	@Required(message = "É obrigatório que uma apólice tenha um segurado.")
	public Segurado segurado;

	// Os campos abaixo são definidos só pelo sistema: @NoBinding impede que
	// um formulário adulterado altere status, apólice, veículo ou vigência.
	@NoBinding
	@ManyToOne
	public Veiculo veiculo;

	@NoBinding
	@OneToOne(cascade = CascadeType.ALL)
	public Apolice apolice;

	@NoBinding
	public Date dataFim;

	// Nota interna escrita pelo ADMIN (action salvarNota). Fora do binding dos formulários.
	@NoBinding
	@Column(length = 1000)
	public String observacao;

	@NoBinding
	@Enumerated(EnumType.STRING)
	public Status status;

	public Seguro() {
		this.status = Status.ATIVO;
	}

	// Quantas vezes a apólice já foi renovada. Cada renovação soma mais 1 ano à
	// vigência e mais 12 parcelas. Só muda pela action Seguros.renovar.
	@NoBinding
	public int renovacoes;

	// A renovação abre nos últimos 30 dias da vigência e continua aberta depois do fim.
	public static final int JANELA_RENOVACAO_DIAS = 30;

	// Vigência: 1 ano a partir da contratação + 1 ano por renovação.
	public void definirVigencia() {
		Calendar fim = Calendar.getInstance();
		fim.setTime(dataContratacao);
		fim.add(Calendar.YEAR, 1 + renovacoes);
		this.dataFim = fim.getTime();
	}

	// Dias entre hoje e o fim da vigência (negativo = já venceu).
	public long diasParaFim() {
		if (dataFim == null) {
			return Long.MAX_VALUE;
		}
		long fim = inicioDoDia(dataFim).getTime();
		long hoje = inicioDoDia(new Date()).getTime();
		return Math.round((fim - hoje) / 86400000d);
	}

	// VIGENTE, A_VENCER (últimos 30 dias) ou VENCIDA.
	public String situacaoVigencia() {
		long dias = diasParaFim();
		if (dias < 0) {
			return "VENCIDA";
		}
		return dias <= JANELA_RENOVACAO_DIAS ? "A_VENCER" : "VIGENTE";
	}

	public boolean emJanelaDeRenovacao() {
		return !"VIGENTE".equals(situacaoVigencia());
	}

	public long parcelasEmAtraso() {
		return Parcela.count("contrato = ?1 and status = ?2 and vencimento < ?3",
				this, StatusParcela.PENDENTE, inicioDoDia(new Date()));
	}

	// null = pode renovar; senão, a mensagem do motivo.
	public String motivoQueImpedeRenovar() {
		if (status == Status.INATIVO) {
			return "Apólice não encontrada";
		}
		if (!emJanelaDeRenovacao()) {
			return "A renovação só fica disponível nos últimos " + JANELA_RENOVACAO_DIAS
					+ " dias da vigência.";
		}
		long atraso = parcelasEmAtraso();
		if (atraso > 0) {
			return "Há " + atraso + " parcela(s) em atraso. Regularize o pagamento no Financeiro antes de renovar.";
		}
		return null;
	}

	// Só ajusta a vigência; quem chama salva o seguro e gera as parcelas novas
	// (Parcela.sincronizar).
	public void renovar() {
		this.renovacoes++;
		definirVigencia();
	}

	public BigDecimal totalPago() {
		BigDecimal total = BigDecimal.ZERO;
		List<Parcela> pagas = Parcela.find("contrato = ?1 and status = ?2", this, StatusParcela.PAGO).fetch();
		for (Parcela p : pagas) {
			total = total.add(p.valor);
		}
		return total;
	}

	/*
	 * Garantia da apólice na data informada, a partir dos pagamentos
	 * (inspirado na Lei 15.040/2024, sem o aviso formal ao segurado):
	 * - SEM_EFEITO: a 1ª parcela estava vencida e sem pagamento;
	 * - SUSPENSA: outra parcela vencida e sem pagamento há mais de 15 dias;
	 * - CANCELADA: parcela vencida e sem pagamento há mais de 45 dias (15 + 30 de suspensão);
	 * - EM_VIGOR: nenhum dos casos acima.
	 * É calculada, não gravada: pagar a parcela em atraso faz a garantia voltar a valer.
	 */
	public String situacaoCoberturaEm(Date quando) {
		Date dia = inicioDoDia(quando);
		String resultado = "EM_VIGOR";
		List<Parcela> parcelas = Parcela.find("contrato = ?1 order by numero", this).fetch();
		for (Parcela p : parcelas) {
			Date venc = inicioDoDia(p.vencimento);
			if (!venc.before(dia)) {
				continue; // ainda não estava vencida nessa data
			}
			boolean pagaAteLa = p.status == StatusParcela.PAGO && p.dataPagamento != null
					&& !inicioDoDia(p.dataPagamento).after(dia);
			if (pagaAteLa) {
				continue;
			}
			if (p.numero == 1) {
				return "SEM_EFEITO";
			}
			long atraso = Math.round((dia.getTime() - venc.getTime()) / 86400000d);
			if (atraso > 45) {
				resultado = "CANCELADA";
			} else if (atraso > 15 && !"CANCELADA".equals(resultado)) {
				resultado = "SUSPENSA";
			}
		}
		return resultado;
	}

	public String situacaoCobertura() {
		return situacaoCoberturaEm(new Date());
	}

	public static String descricaoCobertura(String situacao) {
		if ("SEM_EFEITO".equals(situacao)) {
			return "sem efeito (a 1ª parcela não foi paga no vencimento)";
		} else if ("SUSPENSA".equals(situacao)) {
			return "suspensa (parcela em atraso há mais de 15 dias)";
		} else if ("CANCELADA".equals(situacao)) {
			return "cancelada (parcela em atraso há mais de 45 dias)";
		}
		return "em vigor";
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