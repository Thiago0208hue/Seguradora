package models;

import java.math.BigDecimal;
import java.util.Calendar;

import javax.persistence.Entity;
import javax.persistence.EnumType;
import javax.persistence.Enumerated;

import play.data.validation.Check;
import play.data.validation.CheckWith;
import play.data.validation.Match;
import play.data.validation.Max;
import play.data.validation.Min;
import play.data.validation.Required;
import play.db.jpa.Model;
@Entity
public class Veiculo extends Model{
	@Required(message = "É obrigatório especificar a placa do veículo.")
	@Match(value = "[A-Za-z]{3}[0-9][A-Za-z][0-9]{2}", message = "Placa em formato inválido. Use o padrão Mercosul (ABC1D23).")
	public String placa;

	@Required(message = "Informe a marca do veículo.")
	public String marca;

	@Required(message = "É obrigatório especificar o modelo do veículo.")
	public String modelo;

	@Required(message = "Informe o ano de fabricação.")
	@Min(value = 1900, message = "Ano de fabricação inválido.")
	@CheckWith(value = AnoNaoFuturoCheck.class, message = "O ano de fabricação não pode ser futuro.")
	public Integer anoFabricacao;
	public static class AnoNaoFuturoCheck extends Check {
		@Override
		public boolean isSatisfied(Object objetoValidado, Object valor) {
			if (valor == null) {
				return true;
			}

			int anoInformado = ((Number) valor).intValue();
			int anoAtual = Calendar.getInstance().get(Calendar.YEAR);

			return anoInformado <= anoAtual;
		}
	};

	@Enumerated(EnumType.STRING)
	@Required(message = "Informe o tipo de veículo.")
	public TipoVeiculo tipoVeiculo;
	@Required(message = "Informe o valor do veículo.")
	@Min(value = 1, message = "O valor do veículo deve ser maior que zero.")
	@Max(value = 10000000, message = "O valor do veículo não pode passar de R$ 10.000.000,00.")
	public BigDecimal valorVeiculo;
}
