package models;

import java.util.Calendar;
import java.util.Date;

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

	// Vigência de 1 ano a partir da contratação.
	public void definirVigencia() {
		Calendar fim = Calendar.getInstance();
		fim.setTime(dataContratacao);
		fim.add(Calendar.YEAR, 1);
		this.dataFim = fim.getTime();
	}
}