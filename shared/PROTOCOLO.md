# Protocolo DECK (v1)

Celular (cliente) ⇄ PC (servidor) por **WebSocket** em `ws://<ip>:7531/`. Mensagens JSON, campo `t` = tipo.
Só aceita conexões da rede local (IPs privados e loopback). Nada é exposto à internet.

## Descoberta
- mDNS / DNS-SD: serviço `_deck._tcp`, porta 7531, TXT `name=<nome do PC>`, `v=1`.
- QR Code no PC: `deck://<ip>:<porta>?pin=<PIN>&name=<nome>` (pode repetir `ip` como `&alt=<ip2>`).
- IP manual: o usuário digita IP (porta padrão 7531) e o PIN.
- USB: `adb reverse tcp:7531 tcp:7531` → o celular conecta em `127.0.0.1:7531`.

## Autenticação
1. Cliente abre o socket e manda em até 10 s:
   - já pareado: `{"t":"hello","token":"…","device":"Moto X","v":1}`
   - primeira vez: `{"t":"pair","pin":"123456","device":"Moto X","v":1}`
2. Servidor responde:
   - `{"t":"paired","token":"…","name":"PC-DH"}` (só no pareamento; o cliente guarda o token)
   - `{"t":"error","code":"bad_pin" | "bad_token" | "timeout"}` e fecha.
3. Depois de autenticado o servidor manda o deck inteiro: `{"t":"deck","deck":{…}}`.
   Sempre que o deck mudar no PC (editor, perfil automático), manda de novo.

## Uso
| Direção | Mensagem | Significado |
|---|---|---|
| C → S | `{"t":"press","b":"<id do botão>"}` | tocou num botão |
| S → C | `{"t":"ack","b":"…","ok":true}` | executou (ou `ok:false,"msg":"…"`) |
| S → C | `{"t":"state","b":"…","on":true}` | estado de botão alternável mudou |
| S → C | `{"t":"page","profile":"…","page":"…"}` | o PC pediu para trocar de página/perfil |
| S → C | `{"t":"stats","cpu":23,"ram":61}` | uso do PC em %, a cada 2 s (só se algum botão mostra CPU/RAM) |
| C → S | `{"t":"edit","op":"update","b":"…","patch":{"label":"…","color":"#…","iconColor":"#…","icon":"…"}}` | editar pelo celular |
| C → S | `{"t":"edit","op":"move","b":"…","page":"p2","pos":3}` | mover (troca de lugar se ocupado) |
| C → S | `{"t":"edit","op":"delete","b":"…"}` | apagar |
| — | ping/pong do WebSocket (OkHttp, a cada 4 s) | pong perdido = reconectar |

## Perfil ativo
`deck.profile` é o perfil "de casa" (o aberto no editor). O servidor pode ativar outro sem mudar o arquivo:
- **automático:** cada perfil tem `apps: ["Adobe Premiere Pro.exe", …]`; quando um deles está em foco no PC, ele é ativado.
  Ao focar outro app (fora área de trabalho, menu Iniciar e o próprio DECK) volta ao de casa.
- **por botão:** ação `{"type":"profile","profile":"<id>"}`.
O deck enviado ao celular já vem com `profile` = perfil ativo; as trocas chegam por `{"t":"profile"}`.

## Botões especiais
- **Dois estados:** `"toggle": true, "on": false, "alt": {label, icon, color, iconColor, action}`. No estado 2 o celular mostra `alt` e o PC executa `alt.action`; depois o PC salva `on` e avisa `{"t":"state"}`.
- **Widget:** `"widget": "clock" | "date" | "cpu" | "ram"` mostra o valor no lugar do ícone (relógio e data contam no celular).
- **Macro:** `{"type":"macro","steps":[{"action":{…},"delay":150}, …]}` — executa em ordem, esperando `delay` ms depois de cada passo.

## Modelo do deck
```json
{
  "v": 1,
  "profile": "geral",
  "profiles": [{
    "id": "geral", "name": "Geral", "apps": [],
    "pages": [{
      "id": "p1", "name": "Início", "cols": 4, "rows": 3,
      "buttons": [
        { "id": "b1", "pos": 0, "label": "Calculadora", "icon": "calculator",
          "color": "#1c1c1f", "iconColor": "#ffffff",
          "action": { "type": "open_app", "path": "calc.exe", "args": "" } }
      ]
    }]
  }]
}
```
`pos` = índice na grade (linha × cols + coluna). `icon` = nome da biblioteca, `emoji:🎬` ou `img:<id>` (imagem enviada pelo PC).
Os tipos de ação ficam no PC (`desktop/src/actions`), o celular só envia o id do botão.

## Barra de cima (mídia e volume)

Celular → PC:
- `{t:'mixer'}`: pede o volume. O celular pede a cada 3 s (1,5 s com o painel aberto), só com o app na frente.
- `{t:'vol', set:0..1}` muda o volume geral; `{t:'vol', app:'chrome', set:0..1}` muda o de um app; `mute:'toggle'|true|false` no lugar de `set` silencia.
- `{t:'media', key:'playpause'|'next'|'prev'}`.

PC → celular:
- `{t:'mixer', master, mute, playing, apps:[{id, name, vol, mute, active, icon?}]}`. O ícone (PNG base64) vem só na primeira vez em cada conexão. `playing` é verdadeiro quando algum app está soltando som agora (medidor de pico do Windows); ele decide o ícone play/pause.
- `{t:'vol', app|null, vol, mute}`: resposta a cada `vol`.
- Erro: `{t:'ack', ok:false, msg}`.

## Controle (mouse e teclado)

Celular → PC (sem resposta, a não ser erro em `{t:'ack', ok:false}` no máximo a cada 5 s):
- `{t:'m', x, y}` move o mouse (pixels, relativo). O celular junta os movimentos e manda a cada ~12 ms.
- `{t:'click', b:'left'|'right'|'middle', a:'click'|'down'|'up'|'dbl'}`.
- `{t:'wheel', y, x?}` rola (120 = um dente da rodinha; valores menores rolam suave).
- `{t:'type', text, back}` apaga `back` caracteres e digita `text` (Unicode).
- `{t:'key', keys:'ctrl+shift+esc'}` tecla ou atalho.
