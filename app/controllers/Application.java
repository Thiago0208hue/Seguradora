package controllers;

import play.*;
import play.mvc.*;
import java.util.*;
import models.*;

@With (Autenticador.class)
public class Application extends Controller {

    public static void index() {
        long sinistrosAbertos = 0;
        long renovacoesPendentes = 0;
        String perfil = Autenticador.operadorAtual().perfil;
        if (Login.ADMIN.equals(perfil) || Login.USUARIO.equals(perfil)) {
            sinistrosAbertos = Sinistro.count("status = ?1", StatusSinistro.ABERTO);
            List<Seguro> ativos = Seguro.find("status = ?1", Status.ATIVO).fetch();
            for (Seguro s : ativos) {
                if (s.emJanelaDeRenovacao()) {
                    renovacoesPendentes++;
                }
            }
        }
        // renderArgs: dois contadores iguais (ex.: 0 e 0) são o mesmo objeto Long e
        // render(...) por nome de variável confundiria os nomes.
        renderArgs.put("sinistrosAbertos", sinistrosAbertos);
        renderArgs.put("renovacoesPendentes", renovacoesPendentes);
        render();
    }

}