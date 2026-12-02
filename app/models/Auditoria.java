package models;

import java.util.Date;

import javax.persistence.Entity;
import javax.persistence.EnumType;
import javax.persistence.Enumerated;
import javax.persistence.ManyToOne;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;

import play.db.jpa.Model;

@Entity
public class Auditoria extends Model {

	@ManyToOne(optional = false)
	public Login operador;

	@Enumerated(EnumType.STRING)
	public AcaoAuditoria acao;

	// nome da classe da entidade alterada (Seguro, Segurado...)
	public String entidade;

	public Long entidadeId;

	@Temporal(TemporalType.TIMESTAMP)
	public Date dataHora;

	public static void registrar(Login operador, AcaoAuditoria acao, String entidade, Long entidadeId) {
		Auditoria a = new Auditoria();
		a.operador = operador;
		a.acao = acao;
		a.entidade = entidade;
		a.entidadeId = entidadeId;
		a.dataHora = new Date();
		a.save();
	}
}
