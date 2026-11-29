package models;

import java.math.BigDecimal;
import java.math.RoundingMode;

import javax.persistence.Entity;
import javax.persistence.EnumType;
import javax.persistence.Enumerated;

import play.db.jpa.Model;

@Entity
public class Apolice extends Model {

	@Enumerated(EnumType.STRING)
	public NivelRisco nivelRisco;

	@Enumerated(EnumType.STRING)
	public TipoFranquia tipoFranquia;

	public BigDecimal valorFranquia;

	public BigDecimal valorAnual;

	private static final BigDecimal VALOR_ATE_PONTO_0 = new BigDecimal("60000");
	private static final BigDecimal VALOR_ATE_PONTO_1 = new BigDecimal("150000");
	private static final BigDecimal FRANQUIA_BASE = new BigDecimal("0.03");

	public void calcular(Veiculo v, Cobertura cobertura) {
		this.nivelRisco = calcularRisco(v, cobertura);
		this.tipoFranquia = definirTipoFranquia(this.nivelRisco);
		this.valorFranquia = calcularFranquia(v);
		this.valorAnual = calcularAnuidade(v);
	}

	public NivelRisco calcularRisco(Veiculo v, Cobertura cobertura) {
		int pontos = pontosTipo(v) + pontosValor(v) + pontosCobertura(cobertura);
		if (pontos == 0) {
			return NivelRisco.MUITO_BAIXO;
		} else if (pontos == 1) {
			return NivelRisco.BAIXO;
		} else if (pontos == 2) {
			return NivelRisco.MEDIO;
		} else if (pontos == 3) {
			return NivelRisco.ALTO;
		}
		return NivelRisco.MUITO_ALTO;
	}

	private static TipoFranquia definirTipoFranquia(NivelRisco risco) {
		if (risco == NivelRisco.MUITO_BAIXO || risco == NivelRisco.BAIXO) {
			return TipoFranquia.OBRIGATORIA;
		} else if (risco == NivelRisco.MEDIO) {
			return TipoFranquia.MODERADA;
		}
		return TipoFranquia.MAJORADA;
	}

	public BigDecimal calcularFranquia(Veiculo v) {
		BigDecimal multiplicador = new BigDecimal("2.0");
		if (this.tipoFranquia == TipoFranquia.OBRIGATORIA) {
			multiplicador = new BigDecimal("1.0");
		} else if (this.tipoFranquia == TipoFranquia.MODERADA) {
			multiplicador = new BigDecimal("1.5");
		}
		return v.valorVeiculo.multiply(FRANQUIA_BASE).multiply(multiplicador)
				.setScale(2, RoundingMode.HALF_UP);
	}

	public BigDecimal calcularAnuidade(Veiculo v) {
		BigDecimal taxa = new BigDecimal("0.100");
		if (this.nivelRisco == NivelRisco.MUITO_BAIXO) {
			taxa = new BigDecimal("0.035");
		} else if (this.nivelRisco == NivelRisco.BAIXO) {
			taxa = new BigDecimal("0.045");
		} else if (this.nivelRisco == NivelRisco.MEDIO) {
			taxa = new BigDecimal("0.060");
		} else if (this.nivelRisco == NivelRisco.ALTO) {
			taxa = new BigDecimal("0.080");
		}
		return v.valorVeiculo.multiply(taxa).setScale(2, RoundingMode.HALF_UP);
	}

	private int pontosTipo(Veiculo v) {
		if (v.modelo.tipoVeiculo == TipoVeiculo.CARRO) {
			return 0;
		} else if (v.modelo.tipoVeiculo == TipoVeiculo.MOTO) {
			return 2;
		}
		return 1;
	}

	private int pontosValor(Veiculo v) {
		if (v.valorVeiculo.compareTo(VALOR_ATE_PONTO_0) <= 0) {
			return 0;
		} else if (v.valorVeiculo.compareTo(VALOR_ATE_PONTO_1) <= 0) {
			return 1;
		}
		return 2;
	}

	private int pontosCobertura(Cobertura cobertura) {
		return cobertura == Cobertura.TOTAL ? 1 : 0;
	}
}