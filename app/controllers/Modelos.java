package controllers;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import models.AcaoAuditoria;
import models.Auditoria;
import models.Marca;
import models.Modelo;
import models.Veiculo;
import play.mvc.Controller;
import play.mvc.With;

// Tela de manutenção do catálogo (marcas e modelos). Só o ADMIN: este controller
// não está liberado para os outros perfis no Autenticador.
@With(Autenticador.class)
public class Modelos extends Controller {

	// Só mostra a tela; a lista chega por AJAX (listarAjax).
	public static void listar() {
		render();
	}

	public static void listarAjax(String termo, String tipo) {
		List<Map<String, Object>> json = new ArrayList<Map<String, Object>>();
		for (Modelo m : Catalogo.buscar(null, tipo, termo, 100)) {
			Map<String, Object> item = Catalogo.paraJson(m);
			item.put("emUso", Veiculo.count("modelo = ?1", m));
			json.add(item);
		}
		renderJSON(json);
	}

	public static void form() {
		renderForm(null, "", null, "", "");
	}

	public static void editar(Long id) {
		Modelo m = carregar(id);
		renderForm(m, m.tipoVeiculo.name(), m.marca.id, "", m.nome);
	}

	public static void salvar(Long id, String tipo, Long marcaId, String novaMarca, String nome) {
		checkAuthenticity();
		Modelo existente = (id == null) ? null : Modelo.<Modelo>findById(id);
		if (id != null && existente == null) {
			flash.error("Modelo não encontrado");
			listar();
		}
		String[] erro = new String[1];
		Modelo m = Catalogo.gravar(existente, tipo, marcaId, novaMarca, nome, erro);
		if (m == null) {
			flash.now("error", erro[0]);
			renderForm(existente, tipo, marcaId, novaMarca, nome);
		}
		flash.success(existente == null ? "Modelo cadastrado com sucesso!" : "Modelo atualizado com sucesso!");
		listar();
	}

	// Chamado por AJAX (botão da lista). Não remove modelo que algum veículo usa.
	public static void remover(Long id) {
		checkAuthenticity();
		Map<String, Object> resposta = new HashMap<String, Object>();
		Modelo m = (id == null) ? null : Modelo.<Modelo>findById(id);
		if (m == null) {
			resposta.put("erro", "Modelo não encontrado.");
			renderJSON(resposta);
		}
		long emUso = Veiculo.count("modelo = ?1", m);
		if (emUso > 0) {
			resposta.put("erro", "Não é possível remover: " + emUso + " veículo(s) usam este modelo.");
			renderJSON(resposta);
		}
		Marca marca = m.marca;
		m.delete();
		Auditoria.registrar(Autenticador.operadorAtual(), AcaoAuditoria.REMOVER, "Modelo", id);
		Catalogo.limparMarcaVazia(marca);
		resposta.put("ok", true);
		renderJSON(resposta);
	}

	private static Modelo carregar(Long id) {
		Modelo m = (id == null) ? null : Modelo.<Modelo>findById(id);
		if (m == null) {
			flash.error("Modelo não encontrado");
			listar();
		}
		return m;
	}

	private static void renderForm(Modelo m, String tipo, Long marcaId, String novaMarca, String nome) {
		renderArgs.put("modeloId", m == null ? null : m.id);
		renderArgs.put("tipo", tipo);
		renderArgs.put("marcaId", marcaId);
		renderArgs.put("novaMarca", novaMarca);
		renderArgs.put("nome", nome);
		renderArgs.put("marcas", Marca.find("order by nome").fetch());
		renderTemplate("Modelos/form.html");
	}
}