# iPhone 5S (branco) — mod para Minecraft 1.20.1 (Fabric)

Item **iPhone 5S** com tela estilo iOS 7: bloqueio, tela inicial, botão Início funcional,
Câmera, Fotos (galeria), Ajustes (troca de papel de parede), Relógio, Tempo (clima do mundo)
e o jogo **Cube Dash** (cubo que pula espinhos). Ícones e papéis de parede são originais,
desenhados por código no estilo flat do iOS 7.

## Como compilar
1. Instale o **JDK 17**.
2. Dentro desta pasta rode:  `./gradlew build`  (Windows: `gradlew.bat build`)
3. O mod fica em `build/libs/iphone5s-1.0.0.jar`.

## Como instalar
Minecraft 1.20.1 + **Fabric Loader** + **Fabric API 0.92.2** → coloque o .jar em `.minecraft/mods`.

## Como obter o item
- Crafting: ferro / vidraça / quartzo / redstone  (`IGI` / `QRQ` / `III`)
- ou `/give @s iphone5s:iphone5s`
Clique com o botão direito segurando o iPhone para abrir.

## Controles
- Mouse: toca nos apps; o círculo embaixo é o botão Início.
- ESC ou E: guardar o celular.
- Câmera: setas giram a visão, ESPAÇO ou o botão branco tira a foto (a foto é o que aparece no visor).
- Fotos: roda do mouse rola; setas esquerda/direita trocam de foto; "Papel de parede" usa a foto de fundo.
- Cube Dash: clique ou ESPAÇO para pular.

## Arquivos (em .minecraft/iphone5s/)
- `photos/`      fotos tiradas (PNG)
- `wallpapers/`  coloque PNGs seus aqui e eles aparecem em Ajustes > Papel de parede
- `config.properties` papel de parede atual e recorde do jogo
