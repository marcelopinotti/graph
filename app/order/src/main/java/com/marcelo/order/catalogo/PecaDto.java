package com.marcelo.order.catalogo;

import java.util.List;

public record PecaDto(String codigo, String nome, List<PecaDto> equivalentes) {
}
