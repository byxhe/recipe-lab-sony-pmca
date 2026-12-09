[English (upstream README)](README.md) | **한국어 (RecipeLab Plus)**

# RecipeLab Plus

이 문서는 RecipeLab Plus 포크가 **새로 더한 부분만** 한국어로 설명합니다. Recipe Lab 자체의 기능, 레시피, 호환
카메라, 사용법 등 나머지 내용은 [원본 영어 README](README.md)를 참고하세요.

RecipeLab Plus는 voxivoid가 만든 [voxivoid/recipe-lab-sony-pmca](https://github.com/voxivoid/recipe-lab-sony-pmca)를
바탕으로 하며, [GPL-3.0](LICENSE) 라이선스를 따릅니다. 원본의 라이선스와 제작자 표기는 그대로 유지합니다.

이것은 **비공식 개인 수정판이며, recipelab.io와는 관계가 없습니다**.

## 무엇이 추가됐나

**레시피 이름을 사진에 기록 (ArtistTag).** 레시피를 적용하면 그 레시피 이름을 카메라의 Photographer 항목(EXIF
Artist)에 써 넣고, "저작권 정보 쓰기"(Write Copyright Info) 스위치를 켭니다. 그러면 그 뒤로 찍는 사진의 EXIF에 어떤
레시피로 찍었는지가 남습니다.

- 레시피 쓰기가 성공한 다음, 카메라 설정을 동기화하기 전에 실행됩니다. 실패하면 결과 메시지에 표시됩니다.
- 값은 `Recipe Lab: `으로 시작하고, 편집한 레시피에는 ` (edited)`가 붙습니다. 카메라 항목 크기 안에서 출력 가능한
  ASCII 문자만 씁니다.
- 레시피를 적용하면 기존 Photographer 값은 덮어씁니다.

**내 카메라의 슬롯 찾기 (앱 메뉴 → Photographer tag).** Photographer 문구가 카메라 내부 어디에 저장되는지는 기종마다
다르기 때문에, 앱이 카메라에서 직접 찾아냅니다. 찾는 과정은 모두 설정 저장소를 *읽기만* 합니다. 사용자가 확인하기
전에는 아무것도 쓰지 않으며, 확인한 뒤에도 카드에 있는 기종별 파일 하나만 씁니다.

1. **자동 찾기.** 가운데 버튼을 누르면, 먼저 ILCE-6500에서 알려진 저작권 정보 id 주변만 읽고(1초 미만), 거기서 못 찾을
   때만 알려진 설정 그룹 전체에서 ILCE-6500에서 확인된 모양(47바이트 문자 슬롯 — 사진가 칸이 비어 있어도 됨, 바로 뒤의
   1바이트 스위치, 근처의 46바이트 사본)을 찾습니다. 읽은 그룹과 알려진 id 근처 후보를 왜 골랐는지/뺐는지는 카드 로그에 남습니다. 카드에 있는 최근 사진에 EXIF Artist가 들어 있으면, 그 문구와
   똑같은 값이 든 슬롯으로 후보를 좁힙니다(EXIF 힌트). 딱 하나만 찾으면 그 정보(id, 크기, 현재 문구)를 보여 주고,
   사용자가 확인해야만 저장합니다.
2. **스위치 한 번 바꾸기** (자동 찾기로 못 찾거나 후보가 여러 개일 때). 가운데 버튼으로 첫 스캔을 하고, 앱에서 나와
   카메라의 저작권 정보 메뉴에서 *저작권 정보 쓰기*를 한 번 바꾼 뒤, 다시 돌아와 가운데 버튼을 누릅니다. 값이 바뀐
   1바이트 슬롯이 스위치이고, 그 옆의 문자 슬롯이 Photographer와 그 사본입니다. 글자를 입력할 필요가 없습니다.
3. **표시 문자열** (최후의 수단, 같은 화면에서 왼쪽/오른쪽). 카메라 메뉴에서 Photographer에 `ZZRECIPE`를 입력하면,
   앱이 그 값이 든 슬롯을 찾습니다.

확인한 id는 카드의 `RECIPLAB/ARTIST.TXT`에 기종별로 저장됩니다. **ILCE-6500은 앱에 기본으로 들어 있습니다**
(Photographer `0x010713e2` 47바이트, 사본 `0x010713ee` 46바이트, 스위치 `0x010713e3`, 켜짐 = 2). 이 기종에서는 설정 화면이
id를 이미 안다고 알려 주고, 스캔은 다시 확인할 때만 씁니다. 저장된 id도
기본 id도 없는 기종은 건드리지 않으며, 쓰기 전에는 슬롯 크기를 한 번 더 확인합니다. 사본 슬롯이 없는 기종에는
Photographer와 스위치만 씁니다.

**찾은 id를 공유해 주세요.** 다른 기종에서 슬롯을 찾았다면, 이 포크에 이슈를 열어 `ARTIST.TXT`의 해당 줄(기종, id,
크기)과 그 뒤 사진에 Artist 태그가 실제로 들어갔는지를 알려 주세요. 확인된 항목은 기본 목록에 넣어서, 다음에 같은
기종을 쓰는 사람은 설정 없이 바로 쓸 수 있게 하겠습니다.

## 설치

이 포크는 아직 배포용 APK를 올리지 않았습니다. 원본 README에 있는 다운로드 링크와 릴리스는 원본 프로젝트의 것이라
이 수정 사항이 들어 있지 않습니다.

1. 이 저장소의 `feat/artist-tag` 브랜치를 받아 직접 빌드합니다. 빌드 방법과 필요한 도구는
   [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md)에 있습니다(macOS/Linux는 `./build.sh`, Windows는 `build.cmd`,
   결과물은 `RecipeLab.apk`).
2. 원본 README의 [Installing](README.md#installing) 절차대로 Sony-PMCA-RE로 카메라에 설치합니다. `RecipeLab.apk`
   자리에 직접 빌드한 파일을 쓰면 됩니다.

```
python pmca-console.py install -f RecipeLab.apk
```

다른 키로 서명된 APK는 기존 앱 위에 덮어 설치할 수 없습니다. 이미 원본 Recipe Lab이 설치되어 있다면 먼저
제거해야 할 수 있습니다(원본 README의 [Uninstalling](README.md#uninstalling) 참고).

## 현재 상태

- **이 포크에서 빌드한 앱은 아직 실제 카메라에서 테스트하지 않았습니다.**
- 지금까지 실제 카메라에서 확인된 슬롯 id는 ILCE-6500 것뿐입니다.

## 라이선스와 출처

- GPL-3.0. [voxivoid/recipe-lab-sony-pmca](https://github.com/voxivoid/recipe-lab-sony-pmca)를 바탕으로 합니다.
- 비공식 수정판이며 recipelab.io 및 원본 제작자와 관계가 없습니다.
- 그 밖의 모든 내용은 [원본 영어 README](README.md)를 보세요.
