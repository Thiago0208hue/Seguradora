package jobs;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.Map;

import models.Login;
import models.Marca;
import models.Modelo;
import models.TipoVeiculo;
import play.Logger;
import play.Play;
import play.jobs.Job;
import play.jobs.OnApplicationStart;

@OnApplicationStart
public class Bootstrap extends Job {

	public void doJob() {
		if (Login.count() == 0) {
			Login admin = new Login();
			admin.login = "Admin";
			admin.senha = "Admin1234";
			admin.perfil = "ADMIN";
			admin.nome = "ADM";
			admin.save();

			Login comum = new Login();
			comum.login = "Usuario";
			comum.senha = "Usuario1234";
			comum.perfil = "USUARIO";
			comum.nome = "Atendente";
			comum.save();

			Login financeiro = new Login();
			financeiro.login = "Financeiro";
			financeiro.senha = "Financeiro1234";
			financeiro.perfil = Login.FINANCEIRO;
			financeiro.nome = "Financeiro";
			financeiro.save();
		}
		if (Marca.count() == 0) {
			carregarCatalogo();
		}
	}

	private void carregarCatalogo() {
		File arquivo = Play.getFile("conf/catalogo.csv");
		if (!arquivo.exists()) {
			Logger.warn("Catalogo: arquivo conf/catalogo.csv nao encontrado");
			return;
		}
		Map<String, Marca> marcas = new HashMap<String, Marca>();
		int criados = 0;
		try (BufferedReader br = new BufferedReader(
				new InputStreamReader(new FileInputStream(arquivo), "UTF-8"))) {
			String linha;
			int numero = 0;
			while ((linha = br.readLine()) != null) {
				numero++;
				linha = linha.replace("﻿", "").trim();
				if (linha.isEmpty() || linha.startsWith("#")) {
					continue;
				}
				String[] p = linha.split(";");
				if (p.length < 3) {
					Logger.warn("Catalogo: linha %d ignorada (esperado TIPO;Marca;Modelo)", numero);
					continue;
				}
				try {
					TipoVeiculo tipo = TipoVeiculo.valueOf(p[0].trim().toUpperCase());
					String nomeMarca = p[1].trim();
					String nomeModelo = p[2].trim();

					Marca marca = marcas.get(nomeMarca);
					if (marca == null) {
						marca = Marca.find("nome = ?1", nomeMarca).first();
						if (marca == null) {
							marca = new Marca();
							marca.nome = nomeMarca;
							marca.save();
						}
						marcas.put(nomeMarca, marca);
					}

					long ja = Modelo.count("marca = ?1 and nome = ?2 and tipoVeiculo = ?3",
							marca, nomeModelo, tipo);
					if (ja == 0) {
						Modelo modelo = new Modelo();
						modelo.nome = nomeModelo;
						modelo.tipoVeiculo = tipo;
						modelo.marca = marca;
						modelo.save();
						criados++;
					}
				} catch (IllegalArgumentException e) {
					Logger.warn("Catalogo: linha %d ignorada, tipo invalido: %s", numero, p[0]);
				}
			}
		} catch (Exception e) {
			Logger.error(e, "Catalogo: erro ao ler conf/catalogo.csv");
		}
		Logger.info("Catalogo: %d modelos carregados", criados);
	}
}
