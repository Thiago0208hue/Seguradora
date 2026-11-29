package models;

import javax.persistence.Column;
import javax.persistence.Entity;

import play.data.validation.Required;
import play.db.jpa.Model;

@Entity
public class Marca extends Model {
	@Required(message = "informe a marca do veiculo")
	@Column(unique = true, nullable = false, length = 40)
	public String nome;

}
