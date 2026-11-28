package com.bladeflow.compartilhado;

import java.time.ZoneId;

/** Fuso único do negócio: datas civis, horas de parede e jobs (ADR-0004). */
public final class Fuso {

    public static final ZoneId SAO_PAULO = ZoneId.of("America/Sao_Paulo");

    private Fuso() {}
}
