# Platform wordmarks

Astra identifies each emulated system with a small platform badge. The images
below come from Wikimedia Commons and are marked **public domain** there
(typically `PD-textlogo`, because the wordmark is below the threshold of
copyright). They are used only to identify the platform a ROM belongs to.

| Platform | File in `res/drawable-nodpi` | Wikimedia Commons source |
| --- | --- | --- |
| NES | `platform_nes.png` | [File:NES logo.svg](https://commons.wikimedia.org/wiki/File:NES_logo.svg) |
| SNES | `platform_snes.png` | [File:Super Nintendo Entertainment System logo.svg](https://commons.wikimedia.org/wiki/File:Super_Nintendo_Entertainment_System_logo.svg) |
| Nintendo 64 | `platform_n64.png` | [File:Nintendo 64 wordmark.svg](https://commons.wikimedia.org/wiki/File:Nintendo_64_wordmark.svg) |
| Game Boy | `platform_gb.png` | [File:Game Boy logo.png](https://commons.wikimedia.org/wiki/File:Game_Boy_logo.png) |
| Game Boy Advance | `platform_gba.png` | [File:Game Boy Advance logo.svg](https://commons.wikimedia.org/wiki/File:Game_Boy_Advance_logo.svg) |
| Genesis | `platform_genesis.png` | [File:Sega genesis logo.svg](https://commons.wikimedia.org/wiki/File:Sega_genesis_logo.svg) |
| Master System | `platform_sms.png` | [File:Sega Master System.svg](https://commons.wikimedia.org/wiki/File:Sega_Master_System.svg) |
| Game Gear | `platform_gamegear.png` | [File:Game Gear logo.png](https://commons.wikimedia.org/wiki/File:Game_Gear_logo.png) |
| PlayStation | `platform_ps1.png` | [File:PlayStation logo and wordmark.svg](https://commons.wikimedia.org/wiki/File:PlayStation_logo_and_wordmark.svg) |
| GameCube | `platform_gamecube.png` | [File:Nintendo GameCube Official Logo.svg](https://commons.wikimedia.org/wiki/File:Nintendo_GameCube_Official_Logo.svg) |
| Wii | `platform_wii.png` | [File:Wii.svg](https://commons.wikimedia.org/wiki/File:Wii.svg) |
| Nintendo 3DS | `platform_3ds.png` | [File:Nintendo 3DS logo.svg](https://commons.wikimedia.org/wiki/File:Nintendo_3DS_logo.svg) |

Notes:

- The files are downscaled copies of the Commons previews and keep their
  transparent backgrounds. The Wii mark is recolored to a dark neutral so it
  remains visible on Astra's light badge plate; its geometry is unchanged.
- The Game Gear badge uses the horizontal Commons logo so it fits the square
  badge.
- **PSP** has no verified public-domain wordmark. Astra draws an original
  three-letter `PSP` mark in Compose. **GameCube / Wii** is a combined library
  category, so it uses an original `GC / Wii` letter mark instead of a single
  platform logo.
- Platform names and wordmarks are trademarks of their respective owners.
  Astra is not affiliated with Nintendo, Sega, or Sony. The marks are used
  nominatively to describe which system a ROM runs on.
- The procedural `ConsoleArt` drawings remain the fallback for Arcade,
  compressed archives, and any platform without an image above. They are
  original artwork, not copies of console logos.
