import { Text, View } from 'react-native'
import { Aviso } from '@/components/Aviso'
import { Botao } from '@/components/Botao'
import { Carregando } from '@/components/Carregando'
import { Tela } from '@/components/Tela'
import { textos } from '../textos'
import type { HistoricoVM } from '../viewmodels/useHistoricoVM'
import { CartaoDeAgendamento } from './CartaoDeAgendamento'

const t = textos.historico

export function TelaDeHistorico({ vm }: { vm: HistoricoVM }) {
  return (
    <Tela>
      <View className="gap-2">
        <View className="flex-row">
          <Botao rotulo={t.voltar} variante="link" aoTocar={vm.voltar} />
        </View>
        <Text accessibilityRole="header" className="text-2xl font-semibold text-foreground">
          {t.titulo}
        </Text>
      </View>
      {vm.carregando ? (
        <Carregando texto={t.carregando} />
      ) : vm.erro ? (
        <View className="gap-3">
          <Aviso tipo="erro" texto={t.erro} />
          <Botao rotulo={t.tentarDeNovo} variante="secundario" aoTocar={vm.recarregar} />
        </View>
      ) : vm.agendamentos.length === 0 ? (
        <Aviso texto={t.nenhum} />
      ) : (
        <View className="gap-3">
          {vm.agendamentos.map((a) => (
            <CartaoDeAgendamento key={a.id} a={a} aoTocar={() => vm.abrir(a.id)} />
          ))}
          {vm.temMais ? (
            <Botao
              rotulo={t.mais}
              rotuloCarregando={t.carregandoMais}
              variante="secundario"
              carregando={vm.carregandoMais}
              aoTocar={vm.carregarMais}
            />
          ) : null}
        </View>
      )}
    </Tela>
  )
}
