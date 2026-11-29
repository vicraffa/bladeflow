# P33 — Cadastro da barbearia: mudanças com agenda futura, conta do barbeiro e regras de cadastro

**Status:** Decidido (29/11/2026) · **Bloqueia o banco:** Não (tabelas da V2)

## Contexto
O módulo `cadastro` (unidades, serviços, barbeiros, preços, jornada e bloqueios) vem antes da agenda, que depende dele. Ficaram em aberto:
- Realocação, bloqueio, troca de jornada e inativação de barbeiro com agenda futura seguem a prévia e a redistribuição (P12, P14). Essas são do módulo `agenda`, que ainda não existe.
- O que fazer quando o telefone do barbeiro já tem conta: o dono, que é ADMIN e também corta, ou um cliente.
- Detalhes que a SPEC não fixava: grade dos horários, inativações e quem lê o cadastro.

## Decisão
1. **Mudanças com agenda futura:** neste PR, realocação, bloqueio, jornada e inativação de barbeiro mudam o cadastro direto, porque ainda não há agendamentos. O PR da agenda acrescenta, nessas mesmas rotas, a prévia dos afetados (`GET .../previa`), a confirmação com `idsPrevia` (`422 CONFIRMACAO_NECESSARIA`) e a redistribuição. Isso é **obrigatório** (ADR-0018).
2. **Conta do barbeiro:**
   - **Telefone de conta ativa:** a conta é reaproveitada e ganha o perfil BARBEIRO, mantendo o nome dela. A resposta traz `contaExistente: true`.
   - **Sem conta:** nasce um usuário sem senha, com primeiro acesso pela recuperação de senha.
   - **Conta desativada:** 409 `CONTA_DESATIVADA` (reativar é na Equipe).
   - **Já é barbeiro:** 409 `JA_E_BARBEIRO`.
3. **Grade de 15 minutos** para funcionamento, exceção, jornada e bloqueio. Fora dela: 400.
4. **Intervalos do mesmo dia sem sobreposição** (funcionamento e jornada): 422 `HORARIOS_SOBREPOSTOS`. Intervalos encostados (12:00–13:00 e 13:00–18:00) são aceitos.
5. **Jornada fora do funcionamento é aceita.** A disponibilidade usa a interseção das duas.
6. **Inativações:**
   - unidade com barbeiro ativo não pode ser inativada (409 `UNIDADE_COM_BARBEIROS`);
   - barbeiro não é criado nem realocado em unidade inativa (422 `UNIDADE_INATIVA`);
   - serviço inativo não entra na lista do barbeiro (422 `SERVICO_INATIVO`) e some do app;
   - barbeiro inativo some do app e não pode ser alterado até reativar (422 `BARBEIRO_INATIVO`);
   - inativar barbeiro não tira o perfil nem desativa a conta (isso é na Equipe).
7. **Bloqueio:** só pode ser criado ou apagado enquanto não terminou (422 `BLOQUEIO_ENCERRADO`). O motivo não vai para a auditoria, porque é texto livre e pode conter dado de saúde.
8. **Leitura:**
   - qualquer usuário autenticado vê unidades, exceções, serviços e barbeiros com preços, que o app usa para agendar;
   - inativos, detalhe do barbeiro (jornada) e bloqueios são só do ADMIN;
   - unidade inativa responde 404 para quem não é ADMIN.

Refletido na SPEC 3.1 e 4.1 (v1.21), no ADR-0018 e em `docs/padroes/api.md`.
