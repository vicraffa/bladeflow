import { Text, View } from 'react-native'
import { Aviso } from '@/components/Aviso'
import { Botao } from '@/components/Botao'
import { Carregando } from '@/components/Carregando'
import { Linha } from '@/components/Linha'
import { Tela } from '@/components/Tela'
import { textos } from '../textos'
import type { DetalheVM } from '../viewmodels/useDetalheVM'

const t = textos.detalhe
const r = textos.agendar.resumo

function Topo({ vm, titulo }: { vm: DetalheVM; titulo: string }) {
  return (
    <View className="gap-2">
      <View className="flex-row">
        <Botao rotulo={t.voltar} variante="link" aoTocar={vm.voltar} />
      </View>
      <Text accessibilityRole="header" className="text-2xl font-semibold text-foreground">
        {titulo}
      </Text>
    </View>
  )
}

function Dados({ vm }: { vm: DetalheVM }) {
  return (
    <View className="gap-4 rounded-lg border border-border bg-card p-4">
      <Linha rotulo={r.quando} valor={vm.quando} />
      <Linha rotulo={r.unidade} valor={vm.unidade} />
      <Linha rotulo={r.barbeiro} valor={vm.barbeiro} />
      <View className="gap-1">
        <Text className="text-xs font-medium text-muted-foreground">{r.servicos}</Text>
        {vm.itens.map((i) => (
          <View key={i.id} className="flex-row justify-between gap-3">
            <Text className="text-base text-foreground">{i.nome}</Text>
            <Text className="text-base text-muted-foreground">{i.valor}</Text>
          </View>
        ))}
      </View>
      {vm.valor ? (
        <View className="flex-row justify-between gap-3 border-t border-border pt-3">
          <Text className="flex-1 text-base font-semibold text-foreground">{vm.valor.rotulo}</Text>
          <Text className="text-base font-semibold text-foreground">{vm.valor.valor}</Text>
        </View>
      ) : null}
    </View>
  )
}

function Confirmacao({ vm }: { vm: DetalheVM }) {
  return (
    <View className="gap-3 rounded-lg border border-destructive p-4">
      <Text className="text-base font-semibold text-foreground">{t.confirmacao.titulo}</Text>
      {vm.prazo ? <Text className="text-sm text-foreground">{vm.prazo}</Text> : null}
      <Text className="text-sm text-muted-foreground">{t.confirmacao.semRemarcacao}</Text>
      <Botao
        rotulo={t.confirmacao.sim}
        rotuloCarregando={t.confirmacao.cancelando}
        carregando={vm.cancelando}
        aoTocar={vm.confirmarCancelamento}
      />
      <Botao rotulo={t.confirmacao.nao} variante="secundario" aoTocar={vm.desistir} />
    </View>
  )
}

export function TelaDoAgendamento({ vm }: { vm: DetalheVM }) {
  if (vm.carregando) {
    return (
      <Tela>
        <Carregando texto={t.carregando} />
      </Tela>
    )
  }
  if (vm.erroAoCarregar) {
    return (
      <Tela>
        <Topo vm={vm} titulo={t.titulo} />
        <Aviso tipo="erro" texto={vm.erroAoCarregar} />
        {vm.podeTentarDeNovo ? (
          <Botao rotulo={t.tentarDeNovo} variante="secundario" aoTocar={vm.recarregar} />
        ) : null}
      </Tela>
    )
  }
  if (vm.cancelado) {
    return (
      <Tela rodape={<Botao rotulo={textos.agendar.criado.voltar} aoTocar={vm.voltar} />}>
        <View className="gap-2 pt-6">
          <Text accessibilityRole="header" className="text-2xl font-semibold text-foreground">
            {t.cancelado.titulo}
          </Text>
        </View>
        {vm.cancelado.credito ? <Aviso tipo="sucesso" texto={vm.cancelado.credito} /> : null}
        {vm.cancelamento ? <Linha rotulo={t.status} valor={vm.cancelamento} /> : null}
        <Dados vm={vm} />
      </Tela>
    )
  }
  return (
    <Tela
      rodape={
        vm.podeCancelar && !vm.confirmando ? (
          <Botao rotulo={t.cancelar} variante="secundario" aoTocar={vm.pedirCancelamento} />
        ) : undefined
      }
    >
      <Topo vm={vm} titulo={t.titulo} />
      {vm.erro ? <Aviso tipo="erro" texto={vm.erro} /> : null}
      <Linha rotulo={t.status} valor={vm.cancelamento ?? vm.status} />
      <Dados vm={vm} />
      {vm.confirmando ? <Confirmacao vm={vm} /> : null}
      {vm.jaComecou ? <Aviso texto={t.jaComecou} /> : null}
    </Tela>
  )
}
