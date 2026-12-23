import { ActivityIndicator, Text, View } from 'react-native'
import { Aviso } from '@/components/Aviso'
import { Botao } from '@/components/Botao'
import { Tela } from '@/components/Tela'
import { textos } from '../textos'
import type { InicioVM } from '../viewmodels/useInicioVM'

const t = textos.inicio

export function TelaInicial({ vm }: { vm: InicioVM }) {
  if (vm.carregando) {
    return (
      <Tela>
        <View className="flex-1 items-center justify-center gap-3">
          <ActivityIndicator color="#005c9e" />
          <Text className="text-sm text-muted-foreground">{t.carregando}</Text>
        </View>
      </Tela>
    )
  }
  return (
    <Tela
      rodape={
        <Botao
          rotulo={t.sair}
          rotuloCarregando={t.saindo}
          variante="secundario"
          carregando={vm.saindo}
          aoTocar={vm.sair}
        />
      }
    >
      {vm.erro ? (
        <View className="gap-3 pt-6">
          <Aviso tipo="erro" texto={t.erro} />
          <Botao rotulo={t.tentarDeNovo} variante="secundario" aoTocar={vm.recarregar} />
        </View>
      ) : (
        <View className="gap-4 pt-6">
          <Text accessibilityRole="header" className="text-2xl font-semibold text-foreground">
            {t.saudacao(vm.nome)}
          </Text>
          <View className="gap-1 rounded-lg border border-border bg-card p-4">
            <Text className="text-xs font-medium text-muted-foreground">{t.telefone}</Text>
            <Text className="text-base text-foreground">{vm.telefone}</Text>
          </View>
          <Aviso texto={t.emBreve} />
        </View>
      )}
    </Tela>
  )
}
