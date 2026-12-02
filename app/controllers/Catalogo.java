package controllers;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import models.Modelo;
import models.TipoVeiculo;
import play.mvc.Controller;
import play.mvc.With;

@With(Autenticador.class)
public class Catalogo extends Controller {

	public static void modelos(Long marcaId, String tipo, String termo) {
		StringBuilder jpql = new StringBuilder("1 = 1");
		List<Object> p = new ArrayList<Object>();

		if (marcaId != null) {
			p.add(marcaId);
			jpql.append(" and marca.id = ?" + p.size());
		}
		if (tipo != null && !tipo.trim().isEmpty()) {
			try {
				p.add(TipoVeiculo.valueOf(tipo.trim().toUpperCase()));
				jpql.append(" and tipoVeiculo = ?" + p.size());
			} catch (IllegalArgumentException e) {
				// tipo desconhecido: ignora o filtro
			}
		}
		if (termo != null && !termo.trim().isEmpty()) {
			p.add("%" + termo.trim().toLowerCase() + "%");
			jpql.append(" and lower(concat(marca.nome, ' ', nome)) like ?" + p.size());
		}
		jpql.append(" order by marca.nome, nome");

		List<Modelo> achados = Modelo.find(jpql.toString(), p.toArray()).fetch(8);

		List<Map<String, Object>> json = new ArrayList<Map<String, Object>>();
		for (Modelo m : achados) {
			Map<String, Object> item = new HashMap<String, Object>();
			item.put("id", m.id);
			item.put("nome", m.nome);
			item.put("marca", m.marca.nome);
			item.put("marcaId", m.marca.id);
			item.put("tipo", m.tipoVeiculo.name());
			json.add(item);
		}
		renderJSON(json);
	}
}