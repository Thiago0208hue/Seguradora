package models;

import java.math.BigDecimal;
import java.util.Calendar;
import java.util.Date;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.EnumType;
import javax.persistence.Enumerated;
import javax.persistence.ManyToOne;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;

import play.data.binding.As;
import play.data.binding.NoBinding;
import play.data.validation.Check;
import play.data.validation.CheckWith;
import play.data.validation.MaxSize;
import play.data.validation.Max;
import play.data.validation.Min;
import play.data.validation.Required;
import play.db.jpa.Model;

@Entity
public class Sinistro extends Model {

	// Definidos só pelo sistema (o controller recebe o id da apólice à parte):
	// @NoBinding impede que um formulário adulterado altere apólice, status ou parecer.
	@NoBinding
	@ManyToOne(optional = false)
	public Seguro seguro;

	@As("dd/MM/yyyy")
	@Required(message = "Informe a data da ocorrência.")
	@CheckWith(value = DataNaoFuturaCheck.class, message = "A data da ocorrência não pode ser futura.")
	public Date dataOcorrencia;

	public static class DataNaoFuturaCheck extends Check {
		@Override
		public boolean isSatisfied(Object objetoValidado, Object valor) {
			if (valor == null) {
				return true;
			}
			Calendar hoje = Calendar.getInstance();
			hoje.set(Calendar.HOUR_OF_DAY, 23);
			hoje.set(Calendar.MINUTE, 59);
			hoje.set(Calendar.SECOND, 59);
			hoje.set(Calendar.MILLISECOND, 999);
			return !((Date) valor).after(hoje.getTime());
		}
	}

	@Required(message = "Descreva o ocorrido.")
	@MaxSize(value = 1000, message = "A descrição pode ter no máximo 1000 caracteres.")
	@Column(length = 1000)
	public String descricao;

	@Required(message = "Informe o valor estimado do prejuízo.")
	@Min(value = 1, message = "O valor estimado deve ser maior que zero.")
	@Max(value = 10000000, message = "O valor estimado não pode passar de R$ 10.000.000,00.")
	public BigDecimal valorEstimado;

	@NoBinding
	@Enumerated(EnumType.STRING)
	public StatusSinistro status;

	// Preenchidos na análise (action analisar, só ADMIN).
	@NoBinding
	@Column(length = 1000)
	public String parecer;

	@NoBinding
	@Temporal(TemporalType.TIMESTAMP)
	public Date dataAnalise;

	@NoBinding
	@ManyToOne
	public Login analista;

	@NoBinding
	@Temporal(TemporalType.TIMESTAMP)
	public Date dataRegistro;

	@NoBinding
	@ManyToOne
	public Login registradoPor;

	public Sinistro() {
		this.status = StatusSinistro.ABERTO;
		this.dataRegistro = new Date();
	}
}
