import { Pressable, ScrollView, Text, View } from 'react-native'
import { Aviso } from '@/components/Aviso'
import { Avatar } from '@/components/Avatar'
import { Botao } from '@/components/Botao'
import { Carregando } from '@/components/Carregando'
import { Opcao } from '@/components/Opcao'
import { Pilula } from '@/components/Pilula'
import { Tela } from '@/components/Tela'
import { textos } from '../textos'
import type { AgendarVM } from '../viewmodels/useAgendarVM'

const t = textos.agendar

function Topo({ vm, titulo }: { vm: AgendarVM; titulo: string }) {
  return (
    <View className="gap-2">
      <View className="flex-row items-center justify-between">
        <Botao rotulo={t.voltar} variante="link" aoTocar={vm.voltar} />
        <Text className="text-xs font-medium text-muted-foreground">
          {t.passo(vm.passo + 1, vm.totalDePassos)}
        </Text>
      </View>
      <Text accessibilityRole="header" className="text-2xl font-semibold text-foreground">
        {titulo}
      </Text>
    </View>
  )
}

function ErroAoCarregar({ aoTentar }: { aoTentar: () => void }) {
  return (
    <View className="gap-3">
      <Aviso tipo="erro" texto={t.erroAoCarregar} />
      <Botao rotulo={t.tentarDeNovo} variante="secundario" aoTocar={aoTentar} />
    </View>
  )
}

function Unidades({ vm }: { vm: AgendarVM }) {
  return (
    <Tela>
      <Topo vm={vm} titulo={t.unidade.titulo} />
      {vm.erro ? <Aviso tipo="erro" texto={vm.erro} /> : null}
      {vm.unidades.carregando ? (
        <Carregando texto={t.carregando} />
      ) : vm.unidades.erroAoCarregar ? (
        <ErroAoCarregar aoTentar={vm.unidades.recarregar} />
      ) : vm.unidades.lista.length === 0 ? (
        <Aviso texto={t.unidade.vazio} />
      ) : (
        <View className="gap-3">
          {vm.unidades.lista.map((u) => (
            <Opcao
              key={u.id}
              titulo={u.nome}
              detalhe={u.detalhe}
              selecionada={u.selecionado}
              aoTocar={() => vm.unidades.escolher(u.id)}
            />
          ))}
        </View>
      )}
    </Tela>
  )
}

function Servicos({ vm }: { vm: AgendarVM }) {
  return (
    <Tela
      rodape={
        <Botao
          rotulo={t.servicos.continuar}
          desabilitado={!vm.servicos.podeContinuar}
          aoTocar={vm.servicos.continuar}
        />
      }
    >
      <Topo vm={vm} titulo={t.servicos.titulo} />
      <Text className="text-sm text-muted-foreground">{t.servicos.ajuda}</Text>
      {vm.erro ? <Aviso tipo="erro" texto={vm.erro} /> : null}
      {vm.servicos.carregando ? (
        <Carregando texto={t.carregando} />
      ) : vm.servicos.erroAoCarregar ? (
        <ErroAoCarregar aoTentar={vm.servicos.recarregar} />
      ) : vm.servicos.lista.length === 0 ? (
        <Aviso texto={t.servicos.vazio} />
      ) : (
        <View className="gap-3">
          {vm.servicos.lista.map((s) => (
            <Opcao
              key={s.id}
              tipo="checkbox"
              titulo={s.nome}
              detalhe={s.detalhe}
              selecionada={s.selecionado}
              aoTocar={() => vm.servicos.alternar(s.id)}
            />
          ))}
        </View>
      )}
    </Tela>
  )
}

function CarrosselDeBarbeiros({ vm }: { vm: AgendarVM }) {
  const lista = vm.barbeiros.lista
  if (lista.length === 0) return <Aviso texto={t.barbeiro.vazio} />
  const qualquerUmEscolhido = lista.some((b) => b.iniciais === null && b.selecionado)
  return (
    <View className="gap-2">
      <Text className="text-sm font-medium text-foreground">{t.barbeiro.rotulo}</Text>
      <ScrollView
        horizontal
        showsHorizontalScrollIndicator={false}
        contentContainerClassName="gap-3"
      >
        {lista.map((b) => (
          <Pressable
            key={String(b.id)}
            accessibilityRole="radio"
            accessibilityLabel={b.nome}
            accessibilityHint={b.preco}
            accessibilityState={{ checked: b.selecionado }}
            onPress={() => vm.barbeiros.escolher(b.id)}
            className={`w-28 items-center gap-2 rounded-lg border p-3 ${
              b.selecionado ? 'border-primary bg-primary-subtle' : 'border-border bg-card'
            }`}
          >
            <Avatar iniciais={b.iniciais} selecionado={b.selecionado} />
            <Text numberOfLines={2} className="text-center text-sm font-medium text-foreground">
              {b.nome}
            </Text>
            {b.preco ? (
              <Text numberOfLines={2} className="text-center text-xs text-muted-foreground">
                {b.preco}
              </Text>
            ) : null}
          </Pressable>
        ))}
      </ScrollView>
      {qualquerUmEscolhido ? (
        <Text className="text-xs text-muted-foreground">{t.barbeiro.qualquerUmAjuda}</Text>
      ) : null}
    </View>
  )
}

function Horarios({ vm }: { vm: AgendarVM }) {
  const h = vm.horario
  return (
    <Tela>
      <Topo vm={vm} titulo={t.horario.titulo} />
      {vm.erro ? <Aviso tipo="erro" texto={vm.erro} /> : null}
      <CarrosselDeBarbeiros vm={vm} />
      <View className="gap-2">
        <Text className="text-sm font-medium text-foreground">{t.horario.dia}</Text>
        <ScrollView
          horizontal
          showsHorizontalScrollIndicator={false}
          contentContainerClassName="gap-2"
        >
          {h.dias.map((d) => (
            <Pilula
              key={d.data}
              rotulo={d.rotulo}
              selecionada={d.selecionado}
              aoTocar={() => h.escolherDia(d.data)}
            />
          ))}
        </ScrollView>
      </View>
      <View className="gap-2">
        <Text className="text-sm font-medium text-foreground">{t.horario.horarios}</Text>
        {h.carregando ? (
          <Carregando texto={t.horario.carregando} />
        ) : h.erroAoCarregar ? (
          <Aviso tipo="erro" texto={t.horario.erro} />
        ) : h.lista.length === 0 ? (
          <Aviso texto={t.horario.nenhum} />
        ) : (
          <View className="flex-row flex-wrap gap-2">
            {h.lista.map((x) => (
              <Pilula
                key={x.inicio}
                rotulo={x.hora}
                selecionada={x.selecionado}
                aoTocar={() => h.escolher(x.inicio)}
              />
            ))}
          </View>
        )}
      </View>
    </Tela>
  )
}

function Linha({ rotulo, valor }: { rotulo: string; valor: string }) {
  return (
    <View className="gap-0.5">
      <Text className="text-xs font-medium text-muted-foreground">{rotulo}</Text>
      <Text className="text-base text-foreground">{valor}</Text>
    </View>
  )
}

function Resumo({ vm }: { vm: AgendarVM }) {
  const r = vm.resumo
  return (
    <Tela
      rodape={
        <Botao
          rotulo={t.resumo.confirmar}
          rotuloCarregando={t.resumo.confirmando}
          carregando={vm.confirmando}
          desabilitado={r.bloqueio !== null}
          aoTocar={vm.confirmar}
        />
      }
    >
      <Topo vm={vm} titulo={t.resumo.titulo} />
      {vm.erro ? <Aviso tipo="erro" texto={vm.erro} /> : null}
      {r.bloqueio ? <Aviso tipo="erro" texto={r.bloqueio} /> : null}
      <View className="gap-4 rounded-lg border border-border bg-card p-4">
        <Linha rotulo={t.resumo.unidade} valor={r.unidade} />
        <Linha rotulo={t.resumo.quando} valor={r.quando} />
        <Linha rotulo={t.resumo.barbeiro} valor={r.barbeiro} />
        <View className="gap-1">
          <Text className="text-xs font-medium text-muted-foreground">{t.resumo.servicos}</Text>
          {r.itens.map((i) => (
            <View key={i.id} className="flex-row justify-between gap-3">
              <Text className="text-base text-foreground">{i.nome}</Text>
              <Text className="text-base text-muted-foreground">{i.valor}</Text>
            </View>
          ))}
        </View>
        <View className="flex-row justify-between gap-3 border-t border-border pt-3">
          <Text className="flex-1 text-base font-semibold text-foreground">{t.resumo.total}</Text>
          <Text className="text-base font-semibold text-foreground">{r.total}</Text>
        </View>
      </View>
      <Aviso texto={t.resumo.pagamento} />
    </Tela>
  )
}

function Criado({ vm }: { vm: AgendarVM }) {
  const c = vm.criado
  if (!c) return null
  return (
    <Tela rodape={<Botao rotulo={t.criado.voltar} aoTocar={vm.fechar} />}>
      <View className="gap-2 pt-6">
        <Text accessibilityRole="header" className="text-2xl font-semibold text-foreground">
          {t.criado.titulo}
        </Text>
        <Text className="text-sm text-muted-foreground">{t.criado.subtitulo}</Text>
      </View>
      <View className="gap-4 rounded-lg border border-sucesso-borda bg-sucesso-bg p-4">
        <Linha rotulo={t.resumo.quando} valor={c.quando} />
        <Linha rotulo={t.resumo.unidade} valor={c.unidade} />
        <Linha rotulo={t.resumo.barbeiro} valor={c.barbeiro} />
        <Linha rotulo={t.resumo.servicos} valor={c.servicos} />
        {c.aPagar ? <Linha rotulo={t.resumo.total} valor={c.aPagar} /> : null}
      </View>
    </Tela>
  )
}

export function TelaDeAgendar({ vm }: { vm: AgendarVM }) {
  if (vm.criado) return <Criado vm={vm} />
  switch (vm.passo) {
    case 0:
      return <Unidades vm={vm} />
    case 1:
      return <Servicos vm={vm} />
    case 2:
      return <Horarios vm={vm} />
    default:
      return <Resumo vm={vm} />
  }
}
