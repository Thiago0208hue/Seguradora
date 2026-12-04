package controllers;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

import models.AcaoAuditoria;
import models.Apolice;
import models.Auditoria;
import models.Marca;
import models.Parcela;
import models.Seguro;
import models.Segurado;
import models.Sinistro;
import models.Status;
import models.Veiculo;
import play.data.validation.Valid;
import play.db.jpa.JPA;
import play.mvc.Controller;
import play.mvc.With;

@With(Autenticador.class)
public class Seguros extends Controller {

	public static void form() {
		renderForm(new Seguro(), new Veiculo());
	}

	public static void editar(Long id) {
		Seguro seguro = buscar(id, false);
		renderForm(seguro, seguro.veiculo);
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

	// Só o ADMIN consegue consultar uma apólice já removida (somente leitura).
	public static void detalhar(Long id) {
		Seguro seguro = buscar(id, Autenticador.ehAdmin());
		List<Sinistro> sinistros = Sinistro.find("seguro = ?1 order by dataOcorrencia desc, id desc", seguro).fetch();
		render(seguro, sinistros);
	}

	public static void salvar(@Valid Seguro seguro, @Valid Veiculo veiculo) {
		boolean novo = seguro.id == null;
		if (!novo && seguro.status == Status.INATIVO) {
			// o binding já alterou o objeto carregado: desfaz para não gravar nada
			JPA.em().getTransaction().setRollbackOnly();
			flash.error("Apólice não encontrada");
			listar(null);
		}
		if (validation.hasErrors()) {
			erroNoForm(seguro, veiculo);
		}

		String placa = veiculo.placa.toUpperCase();
		Seguro existente = Seguro.find("veiculo.placa = ?1 and status = ?2", placa, Status.ATIVO).first();
		if (existente != null && !existente.id.equals(seguro.id)) {
			validation.addError("veiculo.placa", "Já existe uma apólice ativa cadastrada para essa placa.");
		}

		Calendar contratacao = Calendar.getInstance();
		contratacao.setTime(seguro.dataContratacao);
		if (veiculo.anoFabricacao > contratacao.get(Calendar.YEAR)) {
			validation.addError("veiculo.anoFabricacao",
					"O ano de fabricação não pode ser posterior ao ano da contratação.");
		}

		if (novo) {
			// o prêmio não pode ser cobrado de uma vigência que já terminou
			Calendar fimVigencia = Calendar.getInstance();
			fimVigencia.setTime(seguro.dataContratacao);
			fimVigencia.add(Calendar.YEAR, 1);
			Calendar hoje = Calendar.getInstance();
			hoje.set(Calendar.HOUR_OF_DAY, 0);
			hoje.set(Calendar.MINUTE, 0);
			hoje.set(Calendar.SECOND, 0);
			hoje.set(Calendar.MILLISECOND, 0);
			if (fimVigencia.before(hoje)) {
				validation.addError("seguro.dataContratacao",
						"A vigência de 12 meses a partir dessa data já teria terminado. Informe uma data dentro do último ano.");
			}
		} else if (Parcela.dataContratacaoConflita(seguro)) {
			validation.addError("seguro.dataContratacao",
					"A data de contratação não pode ser alterada depois que há parcela paga.");
		}

		if (seguro.segurado.status == Status.INATIVO) {
			validation.addError("seguro.segurado", "O segurado selecionado foi removido.");
		}

		if (validation.hasErrors()) {
			erroNoForm(seguro, veiculo);
		}

		veiculo.placa = placa;
		veiculo.save();
		seguro.veiculo = veiculo;
		if (seguro.apolice == null) {
			seguro.apolice = new Apolice();
		}
		seguro.apolice.calcular(veiculo, seguro.cobertura);
		seguro.definirVigencia();
		seguro.save();

		// 12 parcelas no contrato novo; na edição, só as não pagas são atualizadas
		Parcela.sincronizar(seguro);

		Auditoria.registrar(Autenticador.operadorAtual(),
				novo ? AcaoAuditoria.CRIAR : AcaoAuditoria.EDITAR, "Seguro", seguro.id);
		flash.success(novo ? "Apólice cadastrada com sucesso!" : "Apólice atualizada com sucesso!");
		detalhar(seguro.id);
	}

	public static void salvarNota(Long id, String observacao) {
		checkAuthenticity();
		Seguro seguro = buscar(id, false);
		String nota = observacao == null ? "" : observacao.trim();
		if (nota.length() > 1000) {
			flash.error("A nota pode ter no máximo 1000 caracteres.");
			detalhar(id);
		}
		seguro.observacao = nota.isEmpty() ? null : nota;
		seguro.save();
		Auditoria.registrar(Autenticador.operadorAtual(), AcaoAuditoria.EDITAR, "Seguro", seguro.id);

		flash.success("Nota salva com sucesso!");
		detalhar(id);
	}

	public static void remover(Long id) {
		checkAuthenticity();
		Seguro seguro = buscar(id, false);
		seguro.status = Status.INATIVO;
		seguro.save();
		Auditoria.registrar(Autenticador.operadorAtual(), AcaoAuditoria.REMOVER, "Seguro", seguro.id);

		flash.success("Apólice removida com sucesso!");
		java.math.BigDecimal pago = seguro.totalPago();
		if (pago.signum() > 0) {
			flash.error("Esta apólice já recebeu R$ " + String.format(new java.util.Locale("pt", "BR"), "%,.2f", pago)
					+ ". O estorno do valor proporcional ao período não utilizado (menos IOF) precisa ser tratado manualmente.");
		}
		listar(null);
	}

	// Apólices ativas que já entraram na janela de renovação (ou já venceram).
	public static void renovacoes() {
		List<Seguro> ativos = Seguro.find("status = ?1 order by dataFim, id", Status.ATIVO).fetch();
		List<Seguro> seguros = new ArrayList<Seguro>();
		for (Seguro s : ativos) {
			if (s.emJanelaDeRenovacao()) {
				seguros.add(s);
			}
		}
		render(seguros);
	}

	// Renova por mais 12 meses, nas mesmas condições (valor anual e cobertura),
	// e gera as 12 parcelas do novo ano.
	public static void renovar(Long id) {
		checkAuthenticity();
		Seguro seguro = buscar(id, false);
		String motivo = seguro.motivoQueImpedeRenovar();
		if (motivo != null) {
			flash.error(motivo);
			detalhar(id);
		}
		seguro.renovar();
		seguro.save();
		Parcela.sincronizar(seguro);
		Auditoria.registrar(Autenticador.operadorAtual(), AcaoAuditoria.RENOVAR, "Seguro", seguro.id);

		flash.success("Apólice renovada até "
				+ new java.text.SimpleDateFormat("dd/MM/yyyy").format(seguro.dataFim) + ".");
		detalhar(id);
	}

	private static Seguro buscar(Long id, boolean aceitaRemovida) {
		Seguro seguro = (id == null) ? null : Seguro.<Seguro>findById(id);
		if (seguro == null || (seguro.status == Status.INATIVO && !aceitaRemovida)) {
			flash.error("Apólice não encontrada");
			listar(null);
		}
		return seguro;
	}

	// Em edição, o binding já alterou os objetos carregados: não deixa gravar.
	private static void erroNoForm(Seguro seguro, Veiculo veiculo) {
		JPA.em().getTransaction().setRollbackOnly();
		renderForm(seguro, veiculo);
	}

	private static void renderForm(Seguro seguro, Veiculo veiculo) {
		renderArgs.put("seguro", seguro);
		renderArgs.put("veiculo", veiculo);
		renderArgs.put("segurados", Segurado.find("status != ?1", Status.INATIVO).fetch());
		renderArgs.put("marcas", Marca.findAll());
		renderTemplate("Seguros/form.html");
	}
}
