package controllers;

import models.Login;
import play.mvc.Controller;

public class Logado extends Controller {

    public static void form() {
        render();
    }

    public static void logar(String login, String senha) {
        Login u = (login == null || senha == null)
            ? null
            : Login.<Login>find("login = ?1 and senha = ?2", login, senha).first();

        if (u == null) {
            flash.error("Login ou senha inválidos");
            form();
        }
        iniciarSessao(u);
        redirect("/");
    }

    public static void sair() {
        session.clear();
        form();
    }

    public static void registrar() {
        render();
    }

    public static void criar(String nome, String login, String senha) {
        if (nome == null || nome.trim().isEmpty()
                || login == null || login.trim().isEmpty()
                || senha == null || senha.isEmpty()) {
            flash.error("Preencha nome, login e senha.");
            registrar();
        }

        nome = nome.trim();
        login = login.trim().toLowerCase();

        if (nome.length() > 100 || login.length() > 50
                || senha.length() < 8 || senha.length() > 72) {
            flash.error("Confira os limites: nome até 100 caracteres, "
                + "login até 50 e senha entre 8 e 72 caracteres.");
            registrar();
        }

        if (Login.count("lower(login) = ?1", login) > 0) {
            flash.error("Esse login já está cadastrado.");
            registrar();
        }

        Login novo = new Login();
        novo.nome = nome;
        novo.login = login;
        novo.senha = senha;
        novo.perfil = Login.USUARIO;
        novo.save();

        iniciarSessao(novo);
        flash.success("Conta criada com sucesso!");
        redirect("/");
    }

    private static void iniciarSessao(Login u) {
        session.put("usuario", u.login);
        session.put("usuarioId", String.valueOf(u.id));
        session.put("perfil", u.perfil);
        session.put("nome", u.nome != null ? u.nome : u.login);
    }
}
