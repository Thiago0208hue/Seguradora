package controllers;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import models.AcaoAuditoria;
import models.Auditoria;
import models.Parcela;
import models.Status;
import models.StatusParcela;
import play.mvc.Controller;
import play.mvc.With;

// Acesso: ADMIN e FINANCEIRO (regra no Autenticador).
@With(Autenticador.class)
public class Financeiro extends Controller {

	// Lista as parcelas e já mostra o resumo (recebido, a receber, em atraso).
	// Entram as parcelas de contratos ativos e as já pagas (dinheiro recebido
	// continua contando mesmo se o contrato for removido depois).
	public static void listar(String filtro) {
		StatusParcela escolhido = converter(filtro);
		List<Parcela> todas = Parcela.find(
				"status = ?1 or contrato.status = ?2 order by vencimento, contrato.id, numero",
				StatusParcela.PAGO, Status.ATIVO).fetch();

		BigDecimal recebido = BigDecimal.ZERO;
		BigDecimal aReceber = BigDecimal.ZERO;
		BigDecimal emAtraso = BigDecimal.ZERO;
		List<Parcela> parcelas = new ArrayList<Parcela>();
		for (Parcela p : todas) {
			StatusParcela situacao = p.situacao();
			if (situacao == StatusParcela.PAGO) {
				recebido = recebido.add(p.valor);
			} else if (situacao == StatusParcela.ATRASADO) {
				emAtraso = emAtraso.add(p.valor);
			} else {
				aReceber = aReceber.add(p.valor);
			}
			if (escolhido == null || escolhido == situacao) {
				parcelas.add(p);
			}
		}

		// o pagamento é em ordem: só a menor parcela em aberto de cada apólice
		Map<Long, Integer> primeira = new HashMap<Long, Integer>();
		for (Parcela p : todas) {
			if (p.status == StatusParcela.PENDENTE) {
				Integer atual = primeira.get(p.contrato.id);
				if (atual == null || p.numero < atual) {
					primeira.put(p.contrato.id, p.numero);
				}
			}
		}
		Set<Long> pagaveis = new HashSet<Long>();
		for (Parcela p : todas) {
			if (p.status == StatusParcela.PENDENTE && primeira.get(p.contrato.id) == p.numero) {
				pagaveis.add(p.id);
			}
		}
		renderArgs.put("pagaveis", pagaveis);

		// renderArgs: os três valores podem ser o mesmo objeto (BigDecimal.ZERO)
		// e o render(...) por nome de variável confundiria os nomes.
		renderArgs.put("parcelas", parcelas);
		renderArgs.put("recebido", recebido);
		renderArgs.put("aReceber", aReceber);
		renderArgs.put("emAtraso", emAtraso);
		renderArgs.put("filtro", escolhido == null ? null : escolhido.name());
		render();
	}

	public static void pagar(Long id, String filtro) {
		checkAuthenticity();
		Parcela parcela = (id == null) ? null : Parcela.<Parcela>findById(id);
		if (parcela == null || parcela.contrato.status != Status.ATIVO) {
			flash.error("Parcela não encontrada");
			listar(filtro);
		}
		if (parcela.status == StatusParcela.PAGO) {
			flash.error("Essa parcela já foi paga.");
			listar(filtro);
		}
		Parcela proxima = Parcela.proximaPendente(parcela.contrato);
		if (proxima != null && !proxima.id.equals(parcela.id)) {
			flash.error("Pague primeiro a parcela " + proxima.rotulo() + ", que vence antes.");
			listar(filtro);
		}
		parcela.status = StatusParcela.PAGO;
		parcela.dataPagamento = new Date();
		parcela.save();
		Auditoria.registrar(Autenticador.operadorAtual(), AcaoAuditoria.PAGAR, "Parcela", parcela.id);

		flash.success("Parcela " + parcela.rotulo() + " paga com sucesso!");
		listar(filtro);
	}

	private static StatusParcela converter(String filtro) {
		if (filtro == null || filtro.trim().isEmpty()) {
			return null;
		}
		try {
			return StatusParcela.valueOf(filtro.trim().toUpperCase());
		} catch (IllegalArgumentException e) {
			return null;
		}
	}
}
