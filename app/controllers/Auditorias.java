package controllers;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import models.Auditoria;
import models.Segurado;
import models.Seguro;
import models.Status;
import play.mvc.Before;
import play.mvc.Controller;
import play.mvc.With;

@With(Autenticador.class)
public class Auditorias extends Controller {

	@Before
	static void exigirAdmin() {
		if (!"ADMIN".equals(session.get("perfil"))) {
			flash.error("Acesso restrito ao Administrador");
			redirect("/");
		}
	}

	public static void listar() {
		List<Auditoria> registros = Auditoria.find("order by dataHora desc, id desc").fetch();
		Set<Long> seguroRemovidos = new HashSet<Long>();
		for (Seguro s : Seguro.<Seguro>find("status = ?1", Status.INATIVO).<Seguro>fetch()) {
			seguroRemovidos.add(s.id);
		}
		Set<Long> seguradoRemovidos = new HashSet<Long>();
		for (Segurado s : Segurado.<Segurado>find("status = ?1", Status.INATIVO).<Segurado>fetch()) {
			seguradoRemovidos.add(s.id);
		}
		render(registros, seguroRemovidos, seguradoRemovidos);
	}
}
