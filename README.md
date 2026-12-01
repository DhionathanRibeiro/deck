<p align="center"><img src="docs/capa.png" alt="DECK"></p>

<p align="center">
  <a href="../../releases/latest"><b>⬇ Baixar a última versão</b></a> ·
  <a href="#como-instalar">Como instalar</a> ·
  <a href="#usando">Como usar</a> ·
  <a href="#licença-gratuito-proibida-a-venda">Licença</a>
</p>

# DECK

Transforme o celular Android num Stream Deck para o seu PC.

<p align="center"><img src="docs/destaque-1.png" alt="Pareia em segundos"></p>

## Funções

<p align="center"><img src="docs/funcoes.png" alt="Funções do DECK"></p>

- **Abre tudo:** Programas, sites, pastas e arquivos. Arraste um programa para a grade e o botão sai pronto, com o ícone.
- **Atalhos e macros:** Atalhos de teclado, textos prontos, sequências de ações e comandos.
- **Mídia e volume:** Play, pause, próxima e o volume geral ou de cada app aberto, direto no celular.
- **Perfis automáticos:** Um perfil por situação. Abriu o CapCut? O perfil de edição aparece sozinho.
- **Desempenho do PC:** CPU, RAM, GPU e disco ao vivo na tela do celular.
- **Do seu jeito:** Cores, ícones, emojis, páginas e grades de 3×2 até 8×4. Ctrl+Z desfaz.

<p align="center"><img src="docs/instalar.png" alt="Como instalar"></p>

<a id="como-instalar"></a>
## O que instalar

Tudo fica em [**Releases**](../../releases/latest):

| Arquivo | Para quê |
|---|---|
| `Instalar-DECK-1.2.1.exe` | Instala no PC (sem pedir administrador), cria atalho e já abre. |
| `DECK-portatil-1.2.1.exe` | Mesma coisa sem instalar: roda direto do arquivo. |
| `DECK.apk` | App do celular (Android 8 ou mais novo). |
| `DECK-Exemplo.json` | Perfil de exemplo para importar. |

### No PC
1. Rode `Instalar-DECK-1.2.1.exe`. O Windows pode mostrar "O Windows protegeu o computador" (o app não tem assinatura digital): clique em **Mais informações › Executar assim mesmo**.
2. Na primeira vez o Windows pergunta se o DECK pode usar a rede: marque **Redes privadas** e permita.
3. A janela mostra o QR Code e o PIN. Fechar a janela deixa o DECK no ícone da bandeja (perto do relógio).
4. Ele já inicia junto com o Windows. Para desligar isso: botão direito no ícone da bandeja › *Iniciar com o Windows*.

### No celular
- **Sem cabo:** copie o `DECK.apk` para o celular, toque nele e permita *Instalar apps desconhecidos* para o app de arquivos. Para atualizar, é só instalar o novo por cima: o pareamento continua.
- **Pelo cabo (ADB):** ative *Opções do desenvolvedor › Depuração USB* e rode
  `adb install -r dist\DECK.apk`

### Parear
1. PC e celular no mesmo Wi-Fi, com o DECK aberto nos dois.
2. No celular, toque no PC que aparece na lista e digite o PIN, ou use **Ler QR Code**.
3. O celular guarda o pareamento e reconecta sozinho.

**Pelo cabo USB:** rode `adb reverse tcp:7531 tcp:7531` no PC e escolha **Cabo USB** no celular.

## Usando

**No celular**
- Em cima: hora e o botão de ajustes (a bolinha nele mostra a conexão).
- Cartão de mídia: anterior, play/pause, próxima e o volume do PC. Tocar no alto-falante abre o volume de cada app aberto.
- Desempenho do PC: CPU, RAM, GPU e disco.
- Celular deitado: hora, mídia, volume e desempenho ficam numa coluna à esquerda e os botões ocupam o resto da tela, bem maiores.
- Deslize para os lados para trocar de página. Segure um botão para mudar nome, cor e emoji, mover ou apagar.
- Modo descanso: depois de 3 min sem toque vira um relógio. Toque volta; deslizar troca o estilo (Fino, Grosso, Ponteiros, Painel).
- Ajustes: tema (Céu, Escuro, Claro), nomes nos botões, desempenho, tela escura, economia de bateria (60 Hz), modo descanso e estilo do relógio.
- Bateria: fora do app (ou com a tela apagada) por 15 s, a conexão com o PC é desligada e volta sozinha ao abrir. O tema Escuro gasta menos que o Céu na tela OLED.

**No PC (aba Deck)**
- Arraste para reorganizar. Solte um programa, atalho, pasta ou site na janela e o botão sai pronto, com o ícone.
- Clique num botão para escolher a ação: abrir programa, site ou pasta, atalho de teclado, digitar texto, mídia, volume (geral ou de um app), brilho, print, janelas, energia, script, comando, macro, trocar de perfil e widgets (relógio, data, CPU, RAM).
- Botões de dois estados (ex.: mudo/som), confirmação antes de executar e páginas (pastas de botões).
- Perfis: um por situação. Um perfil pode abrir sozinho quando um app fica em primeiro plano (ex.: perfil "Edição" com o CapCut na frente).
- Menu ⋯ › *Importar perfil* / *Exportar perfil*. Para testar, importe `DECK-Exemplo.json` (fica em Releases e na pasta `exemplos/`).
- Ctrl+Z / Ctrl+Y desfazem e refazem.

Os dados ficam em `%APPDATA%\DECK` (deck.json, aparelhos pareados e configurações).

## Desenvolvimento

```
deck/
  desktop/   PC (Electron): bandeja, WebSocket, mDNS, editor, ações
    native/  ajudante em C# (teclado, volume, brilho, janelas, ícones)
  android/   celular (Kotlin + Jetpack Compose, Android 8+)
  shared/    PROTOCOLO.md, geradores de ícones, logo e perfil de exemplo
  exemplos/  perfil de exemplo
  assets/    dhlogo-ilustrator-branco.png (logo usada em todos os pontos de marca)
```

| Tarefa | Comando |
|---|---|
| Rodar o PC | `cd desktop` → `npm install` → `npm start` |
| Compilar o ajudante C# | `cd desktop` → `npm run native` (feche o DECK antes) |
| Instalador + portátil | `cd desktop` → `npm run dist` (sai em `desktop\dist`) |
| APK | `android\build-apk.ps1` (sai em `dist\DECK.apk`; precisa de `JAVA_HOME` com JDK 17 e `ANDROID_HOME` com o Android SDK) |
| Ícones Lucide | `node shared/build-icons.js` |
| Perfil de exemplo | `node shared/build-example.js` |
| Logo | com o PNG em `assets\`, rode `shared\apply-logo.ps1` e gere APK e instalador de novo |

Licenças: fonte Inter (OFL) e ícones Lucide (ISC), em `shared/licenses`.


## Licença: gratuito, proibida a venda

O DECK foi criado por **[Dhionathan Ribeiro](https://dhribeiro.me)** para ajudar a deixar a tecnologia mais acessível e democrática para todo mundo.
É gratuito e de código aberto: qualquer pessoa pode baixar, usar, estudar, modificar e compartilhar de graça.

**Este produto não pode ser vendido.** O autor não autoriza a venda em nenhum momento: nem do DECK, nem de versões modificadas, nem de produtos ou serviços pagos baseados nele. Quem modificar deve manter o aviso de autoria e usar outro nome e outro ícone.

Texto completo em [LICENSE](LICENSE) (MIT + Commons Clause).

© 2026 Dhionathan Ribeiro
