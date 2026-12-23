# P42 — Foto de perfil da equipe

**Status:** Decidido (22/12/2026), para depois do painel v1 · **Bloqueia o banco:** Não (por enquanto)

## Contexto
- O dono pediu foto de perfil para a equipe.
- A SPEC lista "fotos" entre o que fica fora do escopo da v1 (seção de escopo, linha 104).
- Hoje não há onde guardar arquivos, e o backup (pgBackRest, ADR-0014) cobre só o banco.

## Decisão
- A foto entra **depois do painel v1**.
- Ela aparece em três lugares:
  - Equipe;
  - Minha conta, onde a pessoa troca a própria foto;
  - no app do cliente, na escolha do barbeiro.
- Ela **não** aparece nas colunas da agenda nem no passo 3 do novo agendamento.
- O armazenamento, os limites (tamanho e formato) e o backup dos arquivos são decididos num ADR quando chegar a vez.
- A SPEC só muda nesse momento. Até lá, a lista de fora do escopo continua valendo.
