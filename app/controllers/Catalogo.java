package controllers;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import models.AcaoAuditoria;
import models.Auditoria;
import models.Marca;
import models.Modelo;
import models.TipoVeiculo;
import models.Veiculo;
import play.mvc.Controller;
import play.mvc.With;

@With(Autenticador.class)
public class Catalogo extends Controller {

	// letras, números, espaço e . - / + & '
	private static final String NOME_VALIDO = "[\\p{L}\\p{N} .\\-/+&']+";

	// Busca usada pela apólice (máx. 8 resultados).
	public static void modelos(Long marcaId, String tipo, String termo) {
		List<Map<String, Object>> json = new ArrayList<Map<String, Object>>();
		for (Modelo m : buscar(marcaId, tipo, termo, 8)) {
			json.add(paraJson(m));
		}
		renderJSON(json);
	}

	// Cadastro rápido, chamado pelo formulário da apólice quando a busca não acha o modelo.
	public static void criarModelo(String tipo, Long marcaId, String novaMarca, String nome) {
		checkAuthenticity();
		String[] erro = new String[1];
		Modelo m = gravar(null, tipo, marcaId, novaMarca, nome, erro);
		if (m == null) {
			Map<String, Object> resposta = new HashMap<String, Object>();
			resposta.put("erro", erro[0]);
			renderJSON(resposta);
		}
		renderJSON(paraJson(m));
	}

	// ---- métodos de apoio (sem "public": não viram rota) ----

	static List<Modelo> buscar(Long marcaId, String tipo, String termo, int limite) {
		StringBuilder jpql = new StringBuilder("1 = 1");
		List<Object> p = new ArrayList<Object>();
		if (marcaId != null) {
			p.add(marcaId);
			jpql.append(" and marca.id = ?" + p.size());
		}
		TipoVeiculo t = converterTipo(tipo);
		if (t != null) {
			p.add(t);
			jpql.append(" and tipoVeiculo = ?" + p.size());
		}
		if (termo != null && !termo.trim().isEmpty()) {
			p.add("%" + termo.trim().toLowerCase() + "%");
			jpql.append(" and lower(concat(marca.nome, ' ', nome)) like ?" + p.size());
		}
		jpql.append(" order by marca.nome, nome");
		List<Modelo> achados = Modelo.find(jpql.toString(), p.toArray()).fetch(limite);
		return achados;
	}

	static Map<String, Object> paraJson(Modelo m) {
		Map<String, Object> item = new HashMap<String, Object>();
		item.put("id", m.id);
		item.put("nome", m.nome);
		item.put("marca", m.marca.nome);
		item.put("marcaId", m.marca.id);
		item.put("tipo", m.tipoVeiculo.name());
		return item;
	}

	static TipoVeiculo converterTipo(String texto) {
		if (texto == null || texto.trim().isEmpty()) {
			return null;
		}
		try {
			return TipoVeiculo.valueOf(texto.trim().toUpperCase());
		} catch (IllegalArgumentException e) {
			return null;
		}
	}

	private static String limpar(String texto) {
		return texto == null ? "" : texto.trim().replaceAll("\\s+", " ");
	}

	/*
	 * Cria um modelo (existente == null) ou atualiza o existente.
	 * A marca vem de novaMarca (se preenchida; reaproveita a que já existir com o
	 * mesmo nome) ou de marcaId. Devolve null e preenche erro[0] se algo não passar.
	 */
	static Modelo gravar(Modelo existente, String tipoTxt, Long marcaId, String novaMarca,
			String nomeTxt, String[] erro) {
		TipoVeiculo tipo = converterTipo(tipoTxt);
		String nome = limpar(nomeTxt);
		String nomeMarca = limpar(novaMarca);

		if (tipo == null) {
			erro[0] = "Escolha o tipo de veículo.";
			return null;
		}
		if (nome.isEmpty() || nome.length() > 60 || !nome.matches(NOME_VALIDO)) {
			erro[0] = "Informe o nome do modelo (até 60 caracteres; só letras, números e . - / + & ').";
			return null;
		}

		Marca marca = null;
		if (!nomeMarca.isEmpty()) {
			if (nomeMarca.length() > 40 || !nomeMarca.matches(NOME_VALIDO)) {
				erro[0] = "Nome da marca inválido (até 40 caracteres; só letras, números e . - / + & ').";
				return null;
			}
			marca = Marca.find("lower(nome) = ?1", nomeMarca.toLowerCase()).first();
		} else if (marcaId != null) {
			marca = Marca.<Marca>findById(marcaId);
		}
		if (marca == null && nomeMarca.isEmpty()) {
			erro[0] = "Escolha a marca ou informe uma nova.";
			return null;
		}

		long idAtual = (existente == null) ? -1L : existente.id;
		if (marca != null && Modelo.count("marca = ?1 and tipoVeiculo = ?2 and lower(nome) = ?3 and id <> ?4",
				marca, tipo, nome.toLowerCase(), idAtual) > 0) {
			erro[0] = "Esse modelo já existe para essa marca e tipo.";
			return null;
		}
		if (existente != null && existente.tipoVeiculo != tipo
				&& Veiculo.count("modelo = ?1", existente) > 0) {
			erro[0] = "Não é possível mudar o tipo: há veículos cadastrados com este modelo.";
			return null;
		}

		Marca antiga = (existente == null) ? null : existente.marca;
		if (marca == null) {
			marca = new Marca();
			marca.nome = nomeMarca;
			marca.save();
		}
		Modelo m = (existente == null) ? new Modelo() : existente;
		m.marca = marca;
		m.nome = nome;
		m.tipoVeiculo = tipo;
		m.save();
		Auditoria.registrar(Autenticador.operadorAtual(),
				existente == null ? AcaoAuditoria.CRIAR : AcaoAuditoria.EDITAR, "Modelo", m.id);

		if (antiga != null && !antiga.id.equals(marca.id)) {
			limparMarcaVazia(antiga);
		}
		return m;
	}

	// Marca sem nenhum modelo não serve para nada: sai do catálogo.
	static void limparMarcaVazia(Marca marca) {
		if (marca != null && Modelo.count("marca = ?1", marca) == 0) {
			marca.delete();
		}
	}
}