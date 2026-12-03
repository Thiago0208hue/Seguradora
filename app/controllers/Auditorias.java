package controllers;

import java.util.List;

import models.Auditoria;
import play.mvc.Controller;
import play.mvc.With;

// Acesso: só ADMIN (regra no Autenticador).
@With(Autenticador.class)
public class Auditorias extends Controller {

	public static void listar() {
		List<Auditoria> registros = Auditoria.find("order by dataHora desc, id desc").fetch();
		render(registros);
	}
}
