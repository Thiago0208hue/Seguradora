package controllers;

import models.Login;
import play.mvc.Before;
import play.mvc.Controller;

public class Autenticador extends Controller {

	// 1) Precisa estar logado (e a sessão precisa apontar para um Login que existe).
	@Before(priority = 1)
	static void verificar() {
		if (!session.contains("usuario") || operadorAtual() == null) {
			session.clear();
			flash.error("Faça login para continuar");
			Logado.form();
		}
	}

	// 2) O perfil (lido do banco) precisa ter permissão para esta tela.
	@Before(priority = 2)
	static void autorizar() {
		Login operador = operadorAtual();
		// o menu usa o perfil da sessão: mantém em dia se o ADMIN mudou o perfil
		session.put("perfil", operador.perfil);
		if (!permitido(operador.perfil, request.controller, request.actionMethod)) {
			flash.error("Acesso restrito");
			redirect("/");
		}
	}

	/*
	 * ADMIN: tudo.
	 * USUARIO (atendente): cadastra e consulta segurados, apólices e sinistros; não edita,
	 * não remove e não analisa sinistro.
	 * FINANCEIRO: só o setor financeiro.
	 * Usuarios (cadastro e perfis): só ADMIN, porque nenhum outro perfil o inclui abaixo.
	 * A tela inicial é liberada para todos.
	 */
	private static boolean permitido(String perfil, String controller, String acao) {
		if (Login.ADMIN.equals(perfil) || "Application".equals(controller)) {
			return true;
		}
		if (Login.FINANCEIRO.equals(perfil)) {
			return "Financeiro".equals(controller);
		}
		if (Login.USUARIO.equals(perfil)) {
			boolean area = "Seguros".equals(controller) || "Segurados".equals(controller)
					|| "Catalogo".equals(controller) || "Sinistros".equals(controller);
			return area && !alteraRegistroExistente(acao);
		}
		return false;
	}

	// Salvar com algum id preenchido é edição (inclusive veiculo.id, para ninguém
	// alterar um veículo existente por um formulário de "nova apólice").
	private static boolean alteraRegistroExistente(String acao) {
		if ("editar".equals(acao) || "remover".equals(acao) || "salvarNota".equals(acao)
				|| "analisar".equals(acao)) {
			return true;
		}
		return "salvar".equals(acao) && (preenchido("segurado.id") || preenchido("seguro.id")
				|| preenchido("veiculo.id") || preenchido("sinistro.id"));
	}

	private static boolean preenchido(String nome) {
		String valor = params.get(nome);
		return valor != null && !valor.trim().isEmpty();
	}

	// Login de quem está logado (pelo id guardado na sessão).
	// Não é public para não virar rota.
	static Login operadorAtual() {
		String id = session.get("usuarioId");
		if (id == null) {
			return null;
		}
		try {
			return Login.findById(Long.valueOf(id));
		} catch (NumberFormatException e) {
			return null;
		}
	}

	static boolean ehAdmin() {
		Login operador = operadorAtual();
		return operador != null && Login.ADMIN.equals(operador.perfil);
	}
}
