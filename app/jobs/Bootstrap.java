package jobs;

import models.Login;
import models.Marca;
import models.Modelo;
import models.TipoVeiculo;
import play.jobs.OnApplicationStart;
import play.jobs.Job;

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
		}
		if (Marca.count() == 0) {
			cadastrar("Toyota", TipoVeiculo.CARRO, "Corolla", "Hilux", "Yaris");
			cadastrar("Mercedes-Benz", TipoVeiculo.ONIBUS, "O 500 U", "O 500 RS");
			cadastrar("Volvo", TipoVeiculo.ONIBUS, "B290R");
			cadastrar("Scania", TipoVeiculo.ONIBUS, "K 310");
			cadastrar("Scania", TipoVeiculo.CAMINHAO, "R 450");
			cadastrar("Mercedes-Benz", TipoVeiculo.CAMINHAO, "Actros 2651");
			cadastrar("Honda", TipoVeiculo.CARRO, "Civic", "HR-V", "Fit");
			cadastrar("Honda", TipoVeiculo.MOTO, "CG 160", "Biz 125", "PCX");
			cadastrar("Volvo", TipoVeiculo.CARRO, "XC60", "XC90");
			cadastrar("Volvo", TipoVeiculo.CAMINHAO, "FH 540");
		}

	}

	private void cadastrar(String nomeMarca, TipoVeiculo tipo, String... nomesModelos) {
		Marca marca = Marca.find("nome = ?1", nomeMarca).first();
		if (marca == null) {
			marca = new Marca();
			marca.nome = nomeMarca;
			marca.save();
		}
		for (String nomeModelo : nomesModelos) {
			Modelo modelo = new Modelo();
			modelo.nome = nomeModelo;
			modelo.tipoVeiculo = tipo;
			modelo.marca = marca;
			modelo.save();
		}
	}
}