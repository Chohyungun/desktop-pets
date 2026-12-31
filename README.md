# desktop-pets

컴퓨터와 휴대폰 화면 위를 돌아다니는 웰시코기와 노란 고양이입니다. 윈도우, 맥, 안드로이드에서 실행할 수 있습니다.

![웰시코기](docs/corgi.png)

![노란 고양이](docs/cat.png)

평소에는 천천히 걷거나 앉아 있고 가끔 낮잠을 잡니다. 컴퓨터에서는 열려 있는 창 위로 올라가기도 하고, 모니터를 여러 대 쓰면 옆 화면으로도 건너갑니다. 코기는 노란색과 까만색 두 마리가 함께 나오고 엉덩이를 흔들거나 공을 물어 옵니다. 고양이는 한 마리로 시작하며 그르릉거리거나 스크래처를 긁고 기지개를 켭니다.

## 내려받기

| | 윈도우 10, 11 | macOS 12 이상 | 안드로이드 8 이상 |
|---|---|---|---|
| 웰시코기 | [Corgi.exe](../../releases/latest/download/Corgi.exe) | [Corgi-mac.zip](../../releases/latest/download/Corgi-mac.zip) | [CorgiCat.apk](../../releases/latest/download/CorgiCat.apk) |
| 노란 고양이 | [YellowCat.exe](../../releases/latest/download/YellowCat.exe) | [YellowCat-mac.zip](../../releases/latest/download/YellowCat-mac.zip) | 위와 같은 파일 |

### 윈도우

exe 파일을 더블클릭하면 설치 과정 없이 실행됩니다. 서명하지 않은 프로그램이라 처음 열 때 Windows의 PC 보호 창이 나올 수 있는데, 추가 정보를 누르면 실행 버튼이 보입니다.

### 맥

터미널에 아래 명령을 붙여 넣으면 코기와 고양이가 홈 폴더의 Applications에 설치되고 바로 실행됩니다. Apple Silicon과 인텔 맥을 모두 지원합니다.

```bash
curl -fsSL https://raw.githubusercontent.com/Chohyungun/desktop-pets/main/install-mac.sh | bash
```

한 마리만 설치하려면 마지막의 `bash`를 `bash -s corgi` 또는 `bash -s cat`으로 바꿉니다.

zip 파일을 직접 받았다면 압축을 풀고 앱을 응용 프로그램 폴더로 옮긴 뒤 엽니다. 애플의 공증을 받지 않은 앱이라 처음에는 실행이 막힙니다. 시스템 설정의 개인정보 보호 및 보안에서 그래도 열기를 누르면 그다음부터는 바로 열립니다.

### 안드로이드

휴대폰에서 CorgiCat.apk를 받아 열면 설치됩니다. 코기와 고양이가 앱 하나에 들어 있고, 처음 받은 브라우저에서 출처를 알 수 없는 앱 설치를 허용해야 합니다. 갤럭시에서 설치가 차단되면 설정의 보안 및 개인정보 보호에서 보안 위험 자동 차단을 잠시 끄고, 설치한 뒤 다시 켜면 됩니다.

헤엄치던 동물이 앱 아이콘이나 버튼 위에 내려앉는 모습까지 보고 싶으면 [CorgiCat-buttons.apk](../../releases/latest/download/CorgiCat-buttons.apk)를 대신 받습니다. 화면에 있는 버튼의 위치를 알아야 해서 접근성 권한을 쓰는데, 이 권한 때문에 설치할 때 경고가 나오거나 금융 앱이 열리지 않을 수 있습니다. 앱에서 앱 버튼 위에 앉기를 켜야 동작하고, 끄면 권한도 함께 꺼집니다. 두 파일은 같은 앱이라 나중에 다른 쪽을 덮어써서 설치해도 됩니다.

앱을 처음 열면 다른 앱 위에 표시 권한을 묻습니다. 안드로이드 15부터는 파일로 설치한 앱에 이 권한이 바로 켜지지 않을 수 있습니다. 그때는 앱 정보 화면 오른쪽 위의 점 세 개를 눌러 제한된 설정 허용을 고른 뒤 다시 켜면 됩니다.

<img src="docs/android.png" width="280" alt="안드로이드 설정 화면과 화면 아래를 걷는 동물들">

## 사용법

클릭하면 쓰다듬고, 마우스로 끌면 들어서 옮길 수 있습니다. 동물이 없는 곳을 클릭하면 뒤에 있는 창이 그대로 눌립니다.

동물을 우클릭하면 메뉴가 열립니다. 맥에서는 control 키를 누른 채 클릭해도 됩니다. 이 메뉴에서 한 마리씩 내보내거나 더 부를 수 있고, 새로고침과 숨기기, 종료도 할 수 있습니다. 크기 조절과 공 던지기 같은 나머지 기능은 윈도우의 작업 표시줄 알림 영역이나 맥의 메뉴 막대에 있는 동물 아이콘을 누르면 나옵니다.

맥에서는 메뉴 막대 아이콘에서 맥 켤 때 자동 실행을 선택할 수 있습니다.

안드로이드에서는 손가락으로 누르면 쓰다듬고, 끌면 옮기고, 길게 누르면 메뉴가 열립니다. 어떤 동물을 부를지와 크기, 걷는 높이는 앱에서 정합니다. 화면을 가로나 세로로 돌리면 동물이 새 바닥으로 떨어집니다. 가끔 스노클과 튜브를 하고 화면을 헤엄쳐 다니는데, 메뉴에서 헤엄치기를 누르면 바로 시작합니다. 헤엄치는 동안에는 동물이 지나가는 자리의 버튼도 그대로 눌립니다. 화면이 꺼지면 동물도 멈추고, 알림에서 숨기거나 끌 수 있습니다.

## 개인정보

동물이 창 위에 올라갈 수 있도록 다른 창의 위치와 크기를 읽습니다. 창의 제목과 내용은 읽지 않으며, 읽은 값을 저장하거나 외부로 보내지 않습니다. 인터넷은 Google Fonts에서 말풍선 글꼴을 받을 때 사용합니다. 안드로이드 앱은 글꼴이 들어 있어 인터넷 권한을 요청하지 않습니다. CorgiCat.apk는 다른 앱의 화면을 읽지 않고, CorgiCat-buttons.apk는 앱 버튼 위에 앉기를 켰을 때만 버튼의 위치를 읽습니다. 버튼의 글자나 입력한 내용은 읽지 않습니다.

## 직접 빌드하기

그림과 움직임은 `corgi/index.html`과 `cat/index.html`에 Canvas로 작성했습니다. 맥 앱은 이 파일을 Swift의 WKWebView로, 윈도우 앱은 Electron으로, 안드로이드 앱은 WebView로 띄웁니다. 두 HTML 파일은 브라우저에서 바로 열어 볼 수도 있습니다.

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

결과물은 `dist` 폴더에 생깁니다.

안드로이드 앱은 JDK 17 이상과 Android SDK가 있으면 `android` 폴더에서 빌드할 수 있습니다. 결과물은 `android/app/build/outputs/apk` 아래 `basic`과 `buttons` 폴더에 따로 생깁니다.

```bash
./gradlew assembleRelease
```

`v1.0.0`처럼 v로 시작하는 태그를 올리면 GitHub Actions가 윈도우와 맥 파일을 빌드해 Releases에 등록합니다. APK는 업데이트할 때 같은 키로 서명해야 해서 따로 올립니다.

안드로이드 앱에 들어 있는 글꼴은 [Jua](https://fonts.google.com/specimen/Jua)이며 SIL Open Font License를 따릅니다.
