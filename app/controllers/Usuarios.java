package controllers;

import java.util.Arrays;
import java.util.List;

import models.AcaoAuditoria;
import models.Auditoria;
import models.Login;
import play.mvc.Controller;
import play.mvc.With;

// Acesso: só ADMIN (regra no Autenticador: este controller não está liberado
// para nenhum outro perfil). É aqui que as contas são criadas e os perfis alterados.
@With(Autenticador.class)
public class Usuarios extends Controller {

	private static final List<String> PERFIS = Arrays.asList(Login.ADMIN, Login.USUARIO, Login.FINANCEIRO);

	public static void listar() {
		List<Login> usuarios = Login.find("order by nome, login").fetch();
		Login atual = Autenticador.operadorAtual();
		render(usuarios, atual);
	}

	public static void form() {
		renderForm(null, null, Login.USUARIO);
	}

	public static void salvar(String nome, String login, String senha, String perfil) {
		checkAuthenticity();
		nome = nome == null ? "" : nome.trim();
		login = login == null ? "" : login.trim().toLowerCase();
		perfil = perfil == null ? "" : perfil.trim().toUpperCase();

		if (nome.isEmpty()) {
			validation.addError("nome", "Informe o nome do usuário.");
		} else if (nome.length() > 100) {
			validation.addError("nome", "O nome pode ter no máximo 100 caracteres.");
		}
		if (login.isEmpty()) {
			validation.addError("login", "Informe o login.");
		} else if (login.length() > 50) {
			validation.addError("login", "O login pode ter no máximo 50 caracteres.");
		} else if (Login.count("lower(login) = ?1", login) > 0) {
			validation.addError("login", "Esse login já está cadastrado.");
		}
		if (senha == null || senha.length() < 8 || senha.length() > 72) {
			validation.addError("senha", "A senha deve ter entre 8 e 72 caracteres.");
		}
		if (!PERFIS.contains(perfil)) {
			validation.addError("perfil", "Escolha um perfil válido.");
		}
		if (validation.hasErrors()) {
			renderForm(nome, login, PERFIS.contains(perfil) ? perfil : Login.USUARIO);
		}

		Login novo = new Login();
		novo.nome = nome;
		novo.login = login;
		novo.senha = senha;
		novo.perfil = perfil;
		novo.save();
		Auditoria.registrar(Autenticador.operadorAtual(), AcaoAuditoria.CRIAR, "Usuario", novo.id);

		flash.success("Usuário " + novo.login + " cadastrado com sucesso!");
		listar();
	}

	public static void alterarPerfil(Long id, String perfil) {
		checkAuthenticity();
		Login alvo = (id == null) ? null : Login.<Login>findById(id);
		if (alvo == null) {
			flash.error("Usuário não encontrado");
			listar();
		}
		perfil = perfil == null ? "" : perfil.trim().toUpperCase();
		if (!PERFIS.contains(perfil)) {
			flash.error("Perfil inválido.");
			listar();
		}
		// Quem altera é sempre um ADMIN. Impedir a troca do próprio perfil garante
		// que o sistema nunca fique sem administrador.
		if (alvo.id.equals(Autenticador.operadorAtual().id)) {
			flash.error("Você não pode alterar o seu próprio perfil.");
			listar();
		}
		if (perfil.equals(alvo.perfil)) {
			flash.success("O perfil de " + alvo.login + " já era esse.");
			listar();
		}
		alvo.perfil = perfil;
		alvo.save();
		Auditoria.registrar(Autenticador.operadorAtual(), AcaoAuditoria.EDITAR, "Usuario", alvo.id);

		flash.success("Perfil de " + alvo.login + " alterado com sucesso!");
		listar();
	}

	private static void renderForm(String nome, String login, String perfil) {
		renderArgs.put("nome", nome);
		renderArgs.put("login", login);
		renderArgs.put("perfil", perfil);
		renderTemplate("Usuarios/form.html");
	}
}
