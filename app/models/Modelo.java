package models;

import javax.persistence.Entity;
import javax.persistence.Enumerated;
import javax.persistence.ManyToOne;
import javax.persistence.EnumType;
import play.data.validation.Required;
import play.db.jpa.Model;
@Entity

public class Modelo extends Model{
	@ManyToOne
	@Required(message = "Informe a marca.")
	public Marca marca;
@Required(message = "informe o modelo do veiculo.")
	public String nome;
@Enumerated(EnumType.STRING)
@Required(message = "Informe o tipo de veículo.")
public TipoVeiculo tipoVeiculo;
}
