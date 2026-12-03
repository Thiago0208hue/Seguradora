package models;

public enum StatusParcela {
	// No banco só ficam PENDENTE ou PAGO. ATRASADO é calculado em Parcela.situacao().
	PENDENTE, PAGO, ATRASADO
}
