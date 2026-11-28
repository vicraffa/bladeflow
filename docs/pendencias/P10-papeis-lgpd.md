# P10 — Papéis LGPD e canal dos titulares

**Status:** Decidido (28/11/2026) · **Bloqueia o banco:** Não

## Contexto
- Controladora: a barbearia.
- Operador: o desenvolvedor (infra e sistema) e fornecedores (AWS, SMS, Expo).
- Base legal do serviço: execução de contrato (cobre clientes cadastrados pela recepção). Consentimento só para marketing, fora do MVP.

## Perguntas
1. Confirma esses papéis?
2. Qual é o canal dos titulares (e-mail, formulário)? Quem responde?
3. Quem escreve a política de privacidade e os termos?
4. Qual região da AWS (sa-east-1?)

## Proposta
2. E-mail da barbearia, respondido por ela e executado pelo dev. 3. Barbearia, a partir de rascunho técnico do dev. 4. sa-east-1.

## Decisão
Proposta aceita.
1. Controladora: a barbearia. Operadores: o dev (sistema e infra) e os fornecedores (AWS, SMS, Expo). Base legal do serviço: execução de contrato; consentimento só para marketing, fora do MVP.
2. Canal dos titulares: e-mail da barbearia, respondido por ela e executado pelo dev.
3. Política de privacidade e termos: escritos pela barbearia a partir de rascunho técnico do dev.
4. Região AWS: sa-east-1 (São Paulo).

## Revisão (28/11/2026)
Com a troca de infra ([ADR-0014](../adr/0014-infra-vps-hostinger.md)):
1. Operadores: o dev e os fornecedores Hostinger (servidor), AWS (só backups cifrados), SMS e Expo.
4. Dados em São Paulo: servidor no datacenter da Hostinger em São Paulo e backups na AWS sa-east-1.
Os itens 2 e 3 não mudam.
