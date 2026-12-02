package controllers;

import java.util.ArrayList;
import java.util.List;

import models.AcaoAuditoria;
import models.Auditoria;
import models.Segurado;
import models.Seguro;
import models.Status;
import play.db.jpa.JPA;
import play.mvc.Controller;
import play.mvc.With;

@With(Autenticador.class)
public class Segurados extends Controller {

	public static void form() {
		Segurado segurado = new Segurado();
		render(segurado);
	}

	public static void editar(Long id) {
		Segurado segurado = Segurado.findById(id);
		if (segurado == null || segurado.status == Status.INATIVO) {
			flash.error("Segurado não encontrado");
			listar(null);
		}
		renderTemplate("Segurados/form.html", segurado);
	}

	public static void listar(String termo) {
		List<Segurado> segurados = Segurado.find("status != ?1", Status.INATIVO).fetch();
		if (termo != null && !termo.trim().isEmpty()) {
			String texto = termo.trim().toLowerCase();
			String cpfBusca = termo.replaceAll("[^0-9]", "");
			List<Segurado> filtrados = new ArrayList<Segurado>();
			for (Segurado s : segurados) {
				boolean porNome = s.nome != null && s.nome.toLowerCase().contains(texto);
				boolean porCpf = !cpfBusca.isEmpty() && s.cpf != null
						&& s.cpf.replaceAll("[^0-9]", "").contains(cpfBusca);
				if (porNome || porCpf) {
					filtrados.add(s);
				}
			}
			segurados = filtrados;
		}
		render(segurados, termo);
	}

	public static void detalhar(Long id) {
		Segurado segurado = (id == null) ? null : Segurado.<Segurado>findById(id);
		if (segurado == null || segurado.status == Status.INATIVO) {
			flash.error("Segurado não encontrado");
			listar(null);
		}
		render(segurado);
	}


public static void salvar(Segurado segurado) {

    if (segurado.id != null && segurado.status == Status.INATIVO) {
        // o binding já alterou o objeto carregado: desfaz para não gravar nada
        JPA.em().getTransaction().setRollbackOnly();
        flash.error("Segurado não encontrado");
        listar(null);
    }

    String cpfLimpo = segurado.cpf == null
        ? ""
        : segurado.cpf.replaceAll("[^0-9]", "");

    String telefoneLimpo = segurado.telefone == null
        ? ""
        : segurado.telefone.replaceAll("[^0-9]", "");

    segurado.cpf = cpfLimpo;
    segurado.telefone = telefoneLimpo;

    if (segurado.nome != null) {
        segurado.nome = segurado.nome.trim();
    }

    if (segurado.email != null) {
        segurado.email = segurado.email.trim().toLowerCase();
    }

    validation.valid("segurado", segurado);

    if (validation.hasErrors()) {
        renderTemplate("Segurados/form.html", segurado);
        return;
    }

    
    List<Segurado> todos = Segurado.findAll();

    for (Segurado existente : todos) {

        if (segurado.id != null &&
            segurado.id.equals(existente.id)) {
            continue;
        }

        if (existente.status == Status.INATIVO) {
            continue;
        }

        String cpfExistente = existente.cpf == null
            ? ""
            : existente.cpf.replaceAll("[^0-9]", "");

        if (cpfLimpo.equals(cpfExistente)) {
            validation.addError(
                "segurado.cpf",
                "Já existe um segurado com esse CPF."
            );

            renderTemplate("Segurados/form.html", segurado);
            return;
        }
    }

    segurado.nome = segurado.nome.toUpperCase();
    segurado.cpf = cpfLimpo.replaceAll(
        "(\\d{3})(\\d{3})(\\d{3})(\\d{2})",
        "$1.$2.$3-$4"
    );
    segurado.telefone = telefoneLimpo.replaceAll(
        "(\\d{2})(\\d{9})",
        "($1)$2"
    );

    boolean novo = segurado.id == null;
    segurado.save();
    Auditoria.registrar(Autenticador.operadorAtual(),
        novo ? AcaoAuditoria.CRIAR : AcaoAuditoria.EDITAR, "Segurado", segurado.id);

    flash.success("Segurado cadastrado com sucesso!");
    listar(null);
}

	public static void remover(Long id) {
		Segurado segurado = (id == null) ? null : Segurado.<Segurado>findById(id);
		if (segurado == null || segurado.status == Status.INATIVO) {
			flash.error("Segurado não encontrado");
			listar(null);
		}
		if (Seguro.count("segurado = ?1 and status = ?2", segurado, Status.ATIVO) > 0) {
			flash.error("Não é possível remover: o segurado possui apólice ativa. Remova a apólice primeiro.");
			listar(null);
		}
		segurado.status = Status.INATIVO;
		segurado.save();
		Auditoria.registrar(Autenticador.operadorAtual(), AcaoAuditoria.REMOVER, "Segurado", segurado.id);

		flash.success("Segurado removido com sucesso!");
		listar(null);
	}

}