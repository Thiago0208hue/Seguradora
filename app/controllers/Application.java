package controllers;

import play.*;
import play.mvc.*;
import java.util.*;
import models.*;

@With (Autenticador.class)
public class Application extends Controller {

    public static void index() {
        long sinistrosAbertos = 0;
        String perfil = Autenticador.operadorAtual().perfil;
        if (Login.ADMIN.equals(perfil) || Login.USUARIO.equals(perfil)) {
            sinistrosAbertos = Sinistro.count("status = ?1", StatusSinistro.ABERTO);
        }
        render(sinistrosAbertos);
    }

}