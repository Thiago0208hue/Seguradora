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
		Segurado segurado = buscar(id, false);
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

	// Só o ADMIN consegue consultar um segurado já removido (somente leitura).
	public static void detalhar(Long id) {
		Segurado segurado = buscar(id, Autenticador.ehAdmin());
		render(segurado);
	}

	public static void salvar(Segurado segurado) {
		boolean novo = segurado.id == null;
		if (!novo && segurado.status == Status.INATIVO) {
			// o binding já alterou o objeto carregado: desfaz para não gravar nada
			JPA.em().getTransaction().setRollbackOnly();
			flash.error("Segurado não encontrado");
			listar(null);
		}

		segurado.cpf = somenteDigitos(segurado.cpf);
		segurado.telefone = somenteDigitos(segurado.telefone);
		if (segurado.nome != null) {
			segurado.nome = segurado.nome.trim();
		}
		if (segurado.email != null) {
			segurado.email = segurado.email.trim().toLowerCase();
		}

		validation.valid("segurado", segurado);

		String cpfFormatado = segurado.cpf.replaceAll("(\\d{3})(\\d{3})(\\d{3})(\\d{2})", "$1.$2.$3-$4");
		if (!validation.hasErrors()) {
			// o CPF é sempre gravado formatado, então a comparação é direta
			long outros = Segurado.count("cpf = ?1 and status = ?2 and id <> ?3",
					cpfFormatado, Status.ATIVO, novo ? -1L : segurado.id);
			if (outros > 0) {
				validation.addError("segurado.cpf", "Já existe um segurado com esse CPF.");
			}
		}

		if (validation.hasErrors()) {
			// em edição o binding já alterou o objeto carregado: não deixa gravar
			JPA.em().getTransaction().setRollbackOnly();
			renderTemplate("Segurados/form.html", segurado);
		}

		segurado.nome = segurado.nome.toUpperCase();
		segurado.cpf = cpfFormatado;
		segurado.telefone = segurado.telefone.replaceAll("(\\d{2})(\\d{9})", "($1)$2");
		segurado.save();
		Auditoria.registrar(Autenticador.operadorAtual(),
				novo ? AcaoAuditoria.CRIAR : AcaoAuditoria.EDITAR, "Segurado", segurado.id);

		flash.success(novo ? "Segurado cadastrado com sucesso!" : "Segurado atualizado com sucesso!");
		listar(null);
	}

	public static void salvarNota(Long id, String observacao) {
		checkAuthenticity();
		Segurado segurado = buscar(id, false);
		String nota = observacao == null ? "" : observacao.trim();
		if (nota.length() > 1000) {
			flash.error("A nota pode ter no máximo 1000 caracteres.");
			detalhar(id);
		}
		segurado.observacao = nota.isEmpty() ? null : nota;
		segurado.save();
		Auditoria.registrar(Autenticador.operadorAtual(), AcaoAuditoria.EDITAR, "Segurado", segurado.id);

		flash.success("Nota salva com sucesso!");
		detalhar(id);
	}

	public static void remover(Long id) {
		checkAuthenticity();
		Segurado segurado = buscar(id, false);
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

	private static Segurado buscar(Long id, boolean aceitaRemovido) {
		Segurado segurado = (id == null) ? null : Segurado.<Segurado>findById(id);
		if (segurado == null || (segurado.status == Status.INATIVO && !aceitaRemovido)) {
			flash.error("Segurado não encontrado");
			listar(null);
		}
		return segurado;
	}

	private static String somenteDigitos(String texto) {
		return texto == null ? "" : texto.replaceAll("[^0-9]", "");
	}
}
