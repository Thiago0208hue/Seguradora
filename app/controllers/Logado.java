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

    // Não há auto-cadastro: as contas são criadas pelo ADMIN (controller Usuarios).

    private static void iniciarSessao(Login u) {
        session.put("usuario", u.login);
        session.put("usuarioId", String.valueOf(u.id));
        session.put("perfil", u.perfil);
        session.put("nome", u.nome != null ? u.nome : u.login);
    }
}
