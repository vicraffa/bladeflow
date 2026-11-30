# Padrões de design (painel)

Valores exatos dos fundamentos e o catálogo de componentes do painel v1, iguais aos do Figma ([BladeFlow — Painel v1](https://www.figma.com/design/FRfT7uz88IOO9kY8lLnMZQ), páginas Fundamentos e Componentes). Telas e regras de interface em [`painel-v1.md`](../painel-v1.md). Este documento existe para que o `painel/` seja implementado sem depender de abrir o Figma.

**Regra:** o código usa só estes tokens. Cor, espaçamento ou raio fora desta lista exige atualizar este documento e o Figma juntos.

## Cores (tema claro)
Os nomes seguem as variáveis do shadcn/ui. No Figma, a coleção "Tema" tem o modo "Claro" com os mesmos nomes (`cor/…`, `status/…`, `agenda/…`).

### Base e ações
| Variável CSS | Figma | Valor | Uso |
|---|---|---|---|
| `--background` | `cor/background` | `#ffffff` | Fundo das telas |
| `--foreground` | `cor/foreground` | `#09090b` | Texto principal, ícones |
| `--card` | `cor/card` | `#ffffff` | Cartões, painéis, diálogos |
| `--sidebar` | `cor/sidebar` | `#fafafa` | Menu lateral, cabeçalho de tabela, fundo de quadros |
| `--muted` | `cor/muted` | `#f4f4f5` | Fundos neutros (resumos, item de menu ativo, segmento) |
| `--muted-foreground` | `cor/muted-foreground` | `#71717a` | Texto secundário, legendas, ícones inativos |
| `--secondary` | `cor/secondary` | `#f4f4f5` | Botão secundário |
| `--secondary-foreground` | `cor/secondary-foreground` | `#18181b` | Texto do botão secundário |
| `--accent` | `cor/accent` | `#f4f4f5` | Hover de itens |
| `--border` | `cor/border` | `#e4e4e7` | Bordas e divisores |
| `--input` | `cor/input` | `#d4d4d8` | Borda de campos e seleções |
| `--ring` | `cor/ring` | `#005c9e` | Foco (campo em foco com borda de 2 px) |
| `--primary` | `cor/primary` | `#005c9e` | Ação principal, seleção, links, aba ativa |
| `--primary-foreground` | `cor/primary-foreground` | `#ffffff` | Texto e ícone sobre `primary` |
| `--primary-subtle` | `cor/primary-subtle` | `#e8f1f8` | Fundo de opção selecionada, etiqueta Encaixe, contador da aba ativa |
| `--destructive` | `cor/destructive` | `#dc2626` | Ações destrutivas, erro de campo |
| `--destructive-foreground` | `cor/destructive-foreground` | `#ffffff` | Texto e ícone sobre `destructive` |
| `--overlay` | `cor/overlay` | `#09090b` a 40% | Fundo atrás de painel lateral e diálogo |

### Status do agendamento (sempre cor + texto)
| Status | Fundo | Borda | Texto e ícone | Marca extra |
|---|---|---|---|---|
| `AGENDADO` | `#eff6ff` | `#93c5fd` | `#1d4ed8` | ponto |
| `CONCLUIDO` | `#f0fdf4` | `#86efac` | `#15803d` | ✓ "Concluído" |
| `CANCELADO` | `#f4f4f5` | `#d4d4d8` | `#52525b` | ✕ "Cancelado"; nome do cliente riscado |
| `NAO_COMPARECEU` | `#fef2f2` | `#fca5a5` | `#b91c1c` | ✕ "Não compareceu" |
| `NAO_ATUALIZADO` | `#fffbeb` | `#fcd34d` | `#92400e` | ícone de alerta |
| Sem barbeiro | `#f5f3ff` | `#c4b5fd` | `#6d28d9` | ponto |

Variáveis: `--status-<nome>-bg`, `--status-<nome>-borda`, `--status-<nome>-texto`, com `<nome>` em `agendado`, `concluido`, `cancelado`, `nao-compareceu`, `nao-atualizado` e `sem-barbeiro`.

### Agenda
| Variável | Valor | Uso |
|---|---|---|
| `--agenda-bloqueio` | `#e4e4e7` | Bloqueio (com borda tracejada `--input`, traço de 4 px) |
| `--agenda-fora-jornada` | `#f4f4f5` | Fora da jornada e almoço |
| `--agenda-agora` | `#dc2626` | Linha de 2 px e ponto da hora atual |

### Pagamento registrado e avisos
- Pago: fundo, borda e texto do status Concluído.
- Aviso de atenção (encaixe, fora do prazo): fundo, borda e texto do status Não atualizado, com ícone de alerta.
- Aviso informativo: fundo `--muted`, borda `--border`, texto `--muted-foreground`, com ícone de informação.

## Tipografia
Fonte **Inter**, empacotada no painel (`@fontsource-variable/inter`), sem CDN externa ([ADR-0019](../adr/0019-painel-implementacao.md)). Estilos de texto do Figma:

| Estilo | Peso | Tamanho / altura de linha | Uso |
|---|---|---|---|
| Título/24 | 600 | 24 / 32 | Título de página de quadro, login |
| Título/20 | 600 | 20 / 28 | Título da barra superior, de painel lateral e de diálogo |
| Título/16 | 600 | 16 / 24 | Títulos de seção, valores em destaque |
| Texto/16 | 400 | 16 / 24 | Texto corrido maior |
| Texto/14 | 400 | 14 / 20 | Texto padrão, células |
| Texto/14 Médio | 500 | 14 / 20 | Rótulos de campo, botões, primeira coluna |
| Texto/14 Semibold | 600 | 14 / 20 | Nome no cartão, totais |
| Legenda/12 | 400 | 12 / 16 | Ajudas, legendas, segundas linhas |
| Legenda/12 Médio | 500 | 12 / 16 | Status, etiquetas, cabeçalho de tabela, horário do cartão |

Valores em dinheiro sempre `R$ 0,00` (`Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' })`).

## Espaçamento, raio e sombra
- **Espaçamento:** `espaco/1..10` = 4, 8, 12, 16, 20, 24, 32, 40 px (escala do Tailwind: 1, 2, 3, 4, 5, 6, 8, 10).
- **Raio:**
  - `raio/sm` 6 px: itens pequenos, segmento, cartão da agenda;
  - `raio/md` 8 px: botões, campos, tabelas, opções;
  - `raio/lg` 12 px: diálogo, toast, quadros;
  - `raio/full`: status, contadores, avatares.
- **Sombras:**
  - painel lateral: `-8px 0 32px rgba(0,0,0,.18)`;
  - diálogo: `0 16px 48px -8px rgba(0,0,0,.20)`;
  - toast: `0 8px 24px -4px rgba(0,0,0,.12)`;
  - botão flutuante (celular): `0 6px 16px -2px rgba(0,0,0,.18)`;
  - segmento ativo: `0 1px 2px rgba(0,0,0,.08)`.

## Medidas de layout
| Elemento | Medida |
|---|---|
| Menu lateral | 256 px; padding 12/16; item de 36 px |
| Barra superior | 64 px; padding horizontal 24 |
| Conteúdo | padding 24; espaço entre blocos 16 |
| Painel lateral | 520 px, altura total; cabeçalho 24/20; corpo 24 com seções a cada 20–24 e divisores; rodapé fixo 24/16 |
| Diálogo | 500–520 px; padding 24; espaço 16; ações alinhadas à direita |
| Toast | 380 px; canto inferior direito |
| Botão, campo, seleção | altura 36 px; padding horizontal 16 (botão) / 12 (campo) |
| Grade da agenda | 15 min = 24 px; coluna de horas de 56 px; cartão com 4 px de folga lateral e 1 px vertical |
| Celular | 360 px; padding 16; barra superior 12/16; botão flutuante 44 px de altura, 16 px das bordas |
| Tabela | cabeçalho 10/16 em `--sidebar`; linhas 12/16 com divisor `--border` |

## Ícones
**lucide-react**, 16 px e traço 2 (20 px em barras superiores e no logo). Correspondência com o Figma (`Ícone/<nome>`):

| Figma | lucide | Figma | lucide |
|---|---|---|---|
| calendar | `Calendar` | relogio | `Clock` |
| alerta | `TriangleAlert` | check | `Check` |
| usuarios | `Users` | sair | `LogOut` |
| cartao | `CreditCard` | raio (encaixe) | `Zap` |
| grafico | `ChartColumn` | aleatorio (qualquer um) | `Shuffle` |
| loja (cadastros) | `Store` | menu | `Menu` |
| prancheta (planos) | `ClipboardList` | info | `Info` |
| escudo (equipe) | `Shield` | tesoura (logo) | `Scissors` |
| seta-esquerda / direita / baixo | `ChevronLeft` / `ChevronRight` / `ChevronDown` | cadeado | `Lock` |
| mais | `Plus` | usuario / usuario-mais | `User` / `UserPlus` |
| busca | `Search` | dinheiro | `Banknote` |
| fechar | `X` | lapis | `Pencil` |
| anular | `Ban` | filtro | `Filter` |

O ícone de **Pix** no Figma é provisório (um losango). Na implementação, use o símbolo oficial do Pix, conforme o manual de marca do Banco Central.

## Catálogo de componentes
Nome no Figma, variantes e propriedades, e o equivalente no código (shadcn/ui quando existir).

| Figma | Variantes | Propriedades | No código |
|---|---|---|---|
| Botão | Tipo: Primário, Secundário, Contorno, Fantasma, Destrutivo | Rótulo, Mostrar ícone, Ícone | `Button` (`default`, `secondary`, `outline`, `ghost`, `destructive`). Só um primário por área. Ícone na cor do texto do botão |
| Status | Agendado, Concluído, Cancelado, Não compareceu, Não atualizado, Sem barbeiro | — | `Badge` com as cores de status; ponto ou ícone + texto |
| Campo | Estado: Padrão, Foco, Erro | Rótulo, Valor, Ajuda, Mostrar ajuda | `Label` + `Input` + mensagem (react-hook-form). A ajuda quebra linha |
| Caixa de seleção | Marcado: Sim, Não | Rótulo | `Checkbox` + rótulo |
| Segmento | Ativo: Sim, Não | Rótulo | `ToggleGroup` / `Tabs` (Dia, Semana, Mês) |
| Aba | Ativa: Sim, Não | Rótulo, Contador | `Tabs` com contador; ativa com sublinhado de 2 px `--primary` |
| Etiqueta | Tipo: Encaixe, Assinatura, Qualquer um | — | Etiqueta pequena com ícone (Zap, CreditCard, Shuffle) |
| Item de menu | Ativo: Sim, Não | Rótulo, Ícone, Mostrar contador, Contador | Item do menu lateral; ativo com fundo `--muted` e texto semibold |
| Cartão de agendamento | Status: Agendado, Concluído, Cancelado, Não compareceu, Não atualizado | Horário, Cliente, Serviços, Encaixe, Assinatura, Qualquer um | Componente próprio da Agenda: borda esquerda de 3 px e fundo do status; altura pela duração; regras de conteúdo por altura em `painel-v1.md` |
| Opção | Selecionado: Sim, Não | Título, Descrição, Mostrar descrição, Valor, Mostrar valor | `RadioGroup` em cartões; selecionado com borda de 2 px `--primary` e fundo `--primary-subtle` |
| Horário | Estado: Livre, Selecionado, Indisponível | Hora | Botão de horário (76×36); indisponível riscado |
| Forma de pagamento | Selecionada: Sim, Não | Rótulo, Ícone | `RadioGroup` em blocos (Dinheiro, Pix, Cartão) |
| Toast | Tipo: Erro, Sucesso | Título, Mensagem | `Sonner`; mensagem pelo `codigo` |

**Montagens recorrentes** (sem componente próprio no Figma; viram componentes no código):
- **Painel lateral**: cabeçalho, corpo e rodapé.
- **Diálogo**: título, subtítulo, conteúdo e ações.
- **Aviso**: atenção ou informação.
- **Tabela**: cabeçalho e linhas.
- **Seleção**: caixa com seta.
- **Resumo**: linhas de item, divisor e total.
- **Cartão de cliente**: avatar com iniciais, dados e assinatura.
