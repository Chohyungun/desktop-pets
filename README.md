# desktop-pets

컴퓨터 화면 위를 돌아다니는 웰시코기와 노란 고양이입니다. 윈도우와 맥에서 실행할 수 있습니다.

![웰시코기](docs/corgi.png)

![노란 고양이](docs/cat.png)

평소에는 천천히 걷거나 앉아 있고, 가끔 낮잠을 자거나 열려 있는 창 위로 올라갑니다. 모니터를 여러 대 쓰면 옆 화면으로도 건너갑니다. 코기는 노란색과 까만색 두 마리가 함께 나오고 엉덩이를 흔들거나 공을 물어 옵니다. 고양이는 한 마리로 시작하며 그르릉거리거나 스크래처를 긁고 기지개를 켭니다.

## 내려받기

| | 윈도우 10, 11 | macOS 12 이상 |
|---|---|---|
| 웰시코기 | [Corgi.exe](../../releases/latest/download/Corgi.exe) | [Corgi-mac.zip](../../releases/latest/download/Corgi-mac.zip) |
| 노란 고양이 | [YellowCat.exe](../../releases/latest/download/YellowCat.exe) | [YellowCat-mac.zip](../../releases/latest/download/YellowCat-mac.zip) |

### 윈도우

exe 파일을 더블클릭하면 설치 과정 없이 실행됩니다. 서명하지 않은 프로그램이라 처음 열 때 Windows의 PC 보호 창이 나올 수 있는데, 추가 정보를 누르면 실행 버튼이 보입니다.

### 맥

터미널에 아래 명령을 붙여 넣으면 코기와 고양이가 홈 폴더의 Applications에 설치되고 바로 실행됩니다. Apple Silicon과 인텔 맥을 모두 지원합니다.

```bash
curl -fsSL https://raw.githubusercontent.com/Chohyungun/desktop-pets/main/install-mac.sh | bash
```

한 마리만 설치하려면 마지막의 `bash`를 `bash -s corgi` 또는 `bash -s cat`으로 바꿉니다.

zip 파일을 직접 받았다면 압축을 풀고 앱을 응용 프로그램 폴더로 옮긴 뒤 엽니다. 애플의 공증을 받지 않은 앱이라 처음에는 실행이 막힙니다. 시스템 설정의 개인정보 보호 및 보안에서 그래도 열기를 누르면 그다음부터는 바로 열립니다.

## 사용법

클릭하면 쓰다듬고, 마우스로 끌면 들어서 옮길 수 있습니다. 동물이 없는 곳을 클릭하면 뒤에 있는 창이 그대로 눌립니다.

동물을 우클릭하면 메뉴가 열립니다. 맥에서는 control 키를 누른 채 클릭해도 됩니다. 이 메뉴에서 한 마리씩 내보내거나 더 부를 수 있고, 새로고침과 숨기기, 종료도 할 수 있습니다. 크기 조절과 공 던지기 같은 나머지 기능은 윈도우의 작업 표시줄 알림 영역이나 맥의 메뉴 막대에 있는 동물 아이콘을 누르면 나옵니다.

맥에서는 메뉴 막대 아이콘에서 맥 켤 때 자동 실행을 선택할 수 있습니다.

## 개인정보

동물이 창 위에 올라갈 수 있도록 다른 창의 위치와 크기를 읽습니다. 창의 제목과 내용은 읽지 않으며, 읽은 값을 저장하거나 외부로 보내지 않습니다. 인터넷은 Google Fonts에서 말풍선 글꼴을 받을 때 사용합니다.

## 직접 빌드하기

그림과 움직임은 `corgi/index.html`과 `cat/index.html`에 Canvas로 작성했습니다. 맥 앱은 이 파일을 Swift의 WKWebView로, 윈도우 앱은 Electron으로 띄웁니다. 두 HTML 파일은 브라우저에서 바로 열어 볼 수도 있습니다.

맥에서는 Xcode Command Line Tools를 설치한 뒤 다음 명령을 실행합니다.

```bash
bash build-mac.sh corgi
bash build-mac.sh cat
```

윈도우에서는 Node.js를 설치하고 `corgi`나 `cat` 폴더에서 다음 명령을 실행합니다.

```bash
npm install
npm run build
```

결과물은 `dist` 폴더에 생깁니다. `v1.0.0`처럼 v로 시작하는 태그를 올리면 GitHub Actions가 네 개의 파일을 빌드해 Releases에 등록합니다.
