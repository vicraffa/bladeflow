// Apoio dos E2E: hora de São Paulo e chamadas à API de dentro do painel (sessão e CSRF).
import type { Page } from '@playwright/test'

/** Data civil e hora de parede de agora em São Paulo. */
export function agoraEmSaoPaulo(diasAFrente = 0) {
  const partes = new Intl.DateTimeFormat('en-CA', {
    timeZone: 'America/Sao_Paulo',
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    hourCycle: 'h23',
  }).formatToParts(new Date(Date.now() + diasAFrente * 86_400_000))
  const p = (tipo: string) => partes.find((x) => x.type === tipo)?.value ?? ''
  return {
    data: `${p('year')}-${p('month')}-${p('day')}`,
    minutos: Number(p('hour')) * 60 + Number(p('minute')),
  }
}

export function hora(minutos: number) {
  return `${String(Math.floor(minutos / 60)).padStart(2, '0')}:${String(minutos % 60).padStart(2, '0')}`
}

/** Chamada à API de dentro do painel (cookies da sessão e cabeçalho CSRF). */
export async function api<T>(
  page: Page,
  metodo: string,
  caminho: string,
  corpo?: unknown,
): Promise<T> {
  return page.evaluate(
    async ({ metodo, caminho, corpo }) => {
      const csrf = () =>
        document.cookie
          .split(';')
          .map((c) => c.trim())
          .find((c) => c.startsWith('XSRF-TOKEN='))
          ?.slice('XSRF-TOKEN='.length) ?? ''
      const enviar = () =>
        fetch(caminho, {
          method: metodo,
          headers: {
            'Content-Type': 'application/json',
            'X-XSRF-TOKEN': decodeURIComponent(csrf()),
          },
          body: corpo === undefined ? undefined : JSON.stringify(corpo),
        })
      let r = await enviar()
      if (r.status === 401) {
        await fetch('/v1/auth/renovacao', {
          method: 'POST',
          headers: { 'X-XSRF-TOKEN': decodeURIComponent(csrf()) },
        })
        r = await enviar()
      }
      if (!r.ok) throw new Error(`${metodo} ${caminho}: ${r.status} ${await r.text()}`)
      return r.status === 204 ? null : r.json()
    },
    { metodo, caminho, corpo },
  ) as Promise<T>
}
