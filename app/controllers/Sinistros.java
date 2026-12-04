package controllers;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;

import models.AcaoAuditoria;
import models.Auditoria;
import models.Login;
import models.Seguro;
import models.Sinistro;
import models.Status;
import models.StatusSinistro;
import play.data.validation.Valid;
import play.db.jpa.JPA;
import play.mvc.Controller;
import play.mvc.With;

// Acesso: ADMIN e USUARIO (atendente) registram e consultam; só o ADMIN analisa
// (regra no Autenticador: "analisar" conta como alteração de registro existente).
// Versão mínima: regras de cobertura por tipo de sinistro ficam para depois.
@With(Autenticador.class)
public class Sinistros extends Controller {

	public static void listar(String filtro) {
		StatusSinistro escolhido = converter(filtro);
		List<Sinistro> sinistros = (escolhido == null)
				? Sinistro.find("order by dataRegistro desc, id desc").<Sinistro>fetch()
				: Sinistro.find("status = ?1 order by dataRegistro desc, id desc", escolhido).<Sinistro>fetch();
		long abertos = Sinistro.count("status = ?1", StatusSinistro.ABERTO);

		renderArgs.put("sinistros", sinistros);
		renderArgs.put("abertos", abertos);
		renderArgs.put("filtro", escolhido == null ? null : escolhido.name());
		render();
	}

	// seguroId (opcional) vem do botão "Registrar sinistro" da tela da apólice.
	public static void form(Long seguroId) {
		renderForm(new Sinistro(), seguroId);
	}

	public static void detalhar(Long id) {
		Sinistro sinistro = buscar(id);
		render(sinistro);
	}

	public static void salvar(Long seguroId, @Valid Sinistro sinistro) {
		if (sinistro.id != null) {
			// sinistro registrado não é editado; o binding já mexeu no objeto carregado
			JPA.em().getTransaction().setRollbackOnly();
			flash.error("Um sinistro registrado não pode ser alterado.");
			listar(null);
		}

		Seguro seguro = (seguroId == null) ? null : Seguro.<Seguro>findById(seguroId);
		if (seguro == null || seguro.status != Status.ATIVO) {
			validation.addError("seguroId", "Selecione uma apólice ativa.");
		} else if (sinistro.dataOcorrencia != null) {
			// a ocorrência precisa cair dentro da vigência (inclui os anos renovados)
			boolean antes = sinistro.dataOcorrencia.before(seguro.dataContratacao);
			boolean depois = seguro.dataFim != null && sinistro.dataOcorrencia.after(seguro.dataFim);
			if (antes || depois) {
				SimpleDateFormat f = new SimpleDateFormat("dd/MM/yyyy");
				validation.addError("sinistro.dataOcorrencia",
						"A data da ocorrência deve estar dentro da vigência da apólice ("
								+ f.format(seguro.dataContratacao) + " a " + f.format(seguro.dataFim) + ").");
			}
		}
		if (validation.hasErrors()) {
			renderForm(sinistro, seguroId);
		}

		Login operador = Autenticador.operadorAtual();
		sinistro.seguro = seguro;
		sinistro.status = StatusSinistro.ABERTO;
		sinistro.dataRegistro = new Date();
		sinistro.registradoPor = operador;
		sinistro.descricao = sinistro.descricao.trim();
		sinistro.save();
		Auditoria.registrar(operador, AcaoAuditoria.CRIAR, "Sinistro", sinistro.id);

		flash.success("Sinistro registrado com sucesso!");
		String garantia = seguro.situacaoCoberturaEm(sinistro.dataOcorrencia);
		if (!"EM_VIGOR".equals(garantia)) {
			flash.error("Atenção: na data da ocorrência a garantia estava "
					+ Seguro.descricaoCobertura(garantia) + ". O sinistro não poderá ser aprovado.");
		}
		detalhar(sinistro.id);
	}

	public static void analisar(Long id, String decisao, String parecer) {
		checkAuthenticity();
		Sinistro sinistro = buscar(id);
		if (sinistro.status != StatusSinistro.ABERTO) {
			flash.error("Esse sinistro já foi analisado.");
			detalhar(id);
		}
		StatusSinistro resultado = converter(decisao);
		if (resultado == null || resultado == StatusSinistro.ABERTO) {
			flash.error("Escolha aprovar ou negar o sinistro.");
			detalhar(id);
		}
		String texto = (parecer == null) ? "" : parecer.trim();
		if (texto.isEmpty()) {
			flash.error("Escreva o parecer da análise.");
			detalhar(id);
		}
		if (texto.length() > 1000) {
			flash.error("O parecer pode ter no máximo 1000 caracteres.");
			detalhar(id);
		}

		if (resultado == StatusSinistro.APROVADO) {
			// sinistro ocorrido com a garantia sem efeito, suspensa ou cancelada não é pago
			String garantia = sinistro.seguro.situacaoCoberturaEm(sinistro.dataOcorrencia);
			if (!"EM_VIGOR".equals(garantia)) {
				flash.error("Não é possível aprovar: na data da ocorrência a garantia estava "
						+ Seguro.descricaoCobertura(garantia) + ".");
				detalhar(id);
			}
		}

		Login operador = Autenticador.operadorAtual();
		sinistro.status = resultado;
		sinistro.parecer = texto;
		sinistro.dataAnalise = new Date();
		sinistro.analista = operador;
		sinistro.save();
		Auditoria.registrar(operador, AcaoAuditoria.ANALISAR, "Sinistro", sinistro.id);

		flash.success(resultado == StatusSinistro.APROVADO ? "Sinistro aprovado." : "Sinistro negado.");
		detalhar(id);
	}

	private static Sinistro buscar(Long id) {
		Sinistro sinistro = (id == null) ? null : Sinistro.<Sinistro>findById(id);
		if (sinistro == null) {
			flash.error("Sinistro não encontrado");
			listar(null);
		}
		return sinistro;
	}

	// Só apólices ativas aparecem para novo sinistro.
	private static List<Seguro> apolicesElegiveis() {
		return Seguro.find("status = ?1 order by id", Status.ATIVO).fetch();
	}

	private static void renderForm(Sinistro sinistro, Long seguroId) {
		renderArgs.put("sinistro", sinistro);
		renderArgs.put("seguroId", seguroId);
		renderArgs.put("seguros", apolicesElegiveis());
		renderTemplate("Sinistros/form.html");
	}

	private static StatusSinistro converter(String texto) {
		if (texto == null || texto.trim().isEmpty()) {
			return null;
		}
		try {
			return StatusSinistro.valueOf(texto.trim().toUpperCase());
		} catch (IllegalArgumentException e) {
			return null;
		}
	}
}
