import { Text, View } from 'react-native'
import { Aviso } from '@/components/Aviso'
import { Botao } from '@/components/Botao'
import { Carregando } from '@/components/Carregando'
import { Tela } from '@/components/Tela'
import { textos } from '../textos'
import type { InicioVM } from '../viewmodels/useInicioVM'

const t = textos.inicio

export function TelaInicial({ vm }: { vm: InicioVM }) {
  if (vm.carregando) {
    return (
      <Tela>
        <Carregando texto={t.carregando} />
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
        <View className="gap-6 pt-6">
          <Text accessibilityRole="header" className="text-2xl font-semibold text-foreground">
            {t.saudacao(vm.nome)}
          </Text>
          <Botao rotulo={t.agendar} aoTocar={vm.agendar} />
          <View className="gap-3">
            <Text className="text-base font-semibold text-foreground">{t.proximos}</Text>
            {vm.agendamentos.length === 0 ? (
              <Aviso texto={t.nenhum} />
            ) : (
              vm.agendamentos.map((a) => (
                <View key={a.id} className="gap-1 rounded-lg border border-border bg-card p-4">
                  <Text className="text-base font-semibold text-foreground">{a.quando}</Text>
                  <Text className="text-sm text-foreground">{a.servicos}</Text>
                  <Text className="text-sm text-muted-foreground">{a.ondeEComQuem}</Text>
                  <Text
                    className={`text-xs font-medium ${a.aguardando ? 'text-atencao-texto' : 'text-primary'}`}
                  >
                    {a.status}
                  </Text>
                </View>
              ))
            )}
          </View>
        </View>
      )}
    </Tela>
  )
}
