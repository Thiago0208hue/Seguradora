package models;

import javax.persistence.Column;
import javax.persistence.Entity;
import play.db.jpa.Model;

@Entity
public class Login extends Model {

	public static final String ADMIN = "ADMIN";
	public static final String USUARIO = "USUARIO";
	public static final String FINANCEIRO = "FINANCEIRO";

	public String senha;
	public String perfil;
	public String nome;
	@Column(unique = true, nullable = false, length = 50)
	public String login;
}
