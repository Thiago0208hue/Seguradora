package controllers;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

import models.AcaoAuditoria;
import models.Apolice;
import models.Auditoria;
import models.Marca;
import models.Modelo;
import models.Seguro;
import models.Segurado;
import models.Status;
import models.Veiculo;
import play.data.validation.Valid;
import play.db.jpa.JPA;
import play.mvc.Controller;
import play.mvc.With;

@With(Autenticador.class)
public class Seguros extends Controller {

	public static void form() {
		Seguro seguro = new Seguro();
		Veiculo veiculo = new Veiculo();
		List<Segurado> segurados = Segurado.find("status != ?1", Status.INATIVO).fetch();
		carregarCatalogo();
		render(seguro, veiculo, segurados);
	}

	private static void carregarCatalogo() {
		renderArgs.put("marcas", Marca.findAll());
	}

	public static void editar(Long id) {
		Seguro seguro = (id == null) ? null : Seguro.<Seguro>findById(id);
		if (seguro == null || seguro.status == Status.INATIVO) {
			flash.error("Apólice não encontrada");
			listar(null);
		}
		Veiculo veiculo = seguro.veiculo;
		List<Segurado> segurados = Segurado.find("status != ?1", Status.INATIVO).fetch();
		carregarCatalogo();
		renderTemplate("Seguros/form.html", seguro, veiculo, segurados);
	}

	public static void listar(String termo) {
		List<Seguro> seguros = Seguro.find("status != ?1", Status.INATIVO).fetch();
		if (termo != null && !termo.trim().isEmpty()) {
			String texto = termo.trim().toLowerCase();
			String cpfBusca = termo.replaceAll("[^0-9]", "");
			List<Seguro> filtrados = new ArrayList<Seguro>();
			for (Seguro s : seguros) {
				if (s.segurado == null) {
					continue;
				}
				boolean porNome = s.segurado.nome != null && s.segurado.nome.toLowerCase().contains(texto);
				boolean porCpf = !cpfBusca.isEmpty() && s.segurado.cpf != null
						&& s.segurado.cpf.replaceAll("[^0-9]", "").contains(cpfBusca);
				if (porNome || porCpf) {
					filtrados.add(s);
				}
			}
			seguros = filtrados;
		}
		render(seguros, termo);
	}

	public static void detalhar(Long id) {
		Seguro seguro = (id == null) ? null : Seguro.<Seguro>findById(id);
		if (seguro == null || seguro.status == Status.INATIVO) {
			flash.error("Apólice não encontrada");
			listar(null);
		}
		render(seguro);
	}

	public static void salvar(@Valid Seguro seguro, @Valid Veiculo veiculo) {
		if (seguro.id != null && seguro.status == Status.INATIVO) {
			// o binding já alterou o objeto carregado: desfaz para não gravar nada
			JPA.em().getTransaction().setRollbackOnly();
			flash.error("Apólice não encontrada");
			listar(null);
		}
		if (validation.hasErrors()) {
			List<Segurado> segurados = Segurado.find("status != ?1", Status.INATIVO).fetch();
			carregarCatalogo();
			renderTemplate("Seguros/form.html", seguro, veiculo, segurados);
		}
		String placaFormatada = veiculo.placa.toUpperCase();
		Seguro existente = Seguro.find("veiculo.placa = ?1 and status = ?2", placaFormatada, Status.ATIVO).first();
		if (existente != null && !existente.id.equals(seguro.id)) {
			validation.addError("veiculo.placa", "Já existe uma apólice ativa cadastrada para essa placa.");
		}

		Calendar contratacao = Calendar.getInstance();
		contratacao.setTime(seguro.dataContratacao);
		if (veiculo.anoFabricacao > contratacao.get(Calendar.YEAR)) {
			validation.addError("veiculo.anoFabricacao",
					"O ano de fabricação não pode ser posterior ao ano da contratação.");
		}

		if (validation.hasErrors()) {
			List<Segurado> segurados = Segurado.find("status != ?1", Status.INATIVO).fetch();
			carregarCatalogo();
			renderTemplate("Seguros/form.html", seguro, veiculo, segurados);
		}

		boolean novo = seguro.id == null;
		veiculo.placa = placaFormatada;
		veiculo.save();
		seguro.veiculo = veiculo;
		if (seguro.apolice == null) {
			seguro.apolice = new Apolice();
		}
		seguro.apolice.calcular(veiculo, seguro.cobertura);

		seguro.save();
		Auditoria.registrar(Autenticador.operadorAtual(),
				novo ? AcaoAuditoria.CRIAR : AcaoAuditoria.EDITAR, "Seguro", seguro.id);
		flash.success("Apólice cadastrada com sucesso!");
		detalhar(seguro.id);
	}

	public static void remover(Long id) {
		Seguro seguro = (id == null) ? null : Seguro.<Seguro>findById(id);
		if (seguro == null || seguro.status == Status.INATIVO) {
			flash.error("Apólice não encontrada");
			listar(null);
		}
		seguro.status = Status.INATIVO;
		seguro.save();
		Auditoria.registrar(Autenticador.operadorAtual(), AcaoAuditoria.REMOVER, "Seguro", seguro.id);

		flash.success("Apólice removida com sucesso!");
		listar(null);
	}
}