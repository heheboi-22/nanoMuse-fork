# nanoMuse Android CI builder: JDK 21 + Android SDK/NDK + Go, versions pinned
# to what .github/workflows/android.yml used via setup actions.
FROM ubuntu:24.04

ENV DEBIAN_FRONTEND=noninteractive \
    ANDROID_HOME=/opt/android-sdk \
    ANDROID_SDK_ROOT=/opt/android-sdk \
    NDK_VERSION=27.2.12479018 \
    JAVA_HOME=/usr/lib/jvm/temurin-21-jdk-amd64 \
    GOPATH=/root/go \
    PATH=/usr/local/go/bin:/root/go/bin:/opt/android-sdk/cmdline-tools/latest/bin:/opt/android-sdk/platform-tools:/usr/lib/jvm/temurin-21-jdk-amd64/bin:$PATH

RUN apt-get update && apt-get install -y --no-install-recommends \
      ca-certificates curl git unzip zip xz-utils file \
      build-essential pkg-config python3 \
      gnupg apt-transport-https \
    && curl -fsSL https://packages.adoptium.net/artifactory/api/gpg/key/public \
       | gpg --dearmor -o /usr/share/keyrings/adoptium.gpg \
    && echo "deb [signed-by=/usr/share/keyrings/adoptium.gpg] https://packages.adoptium.net/artifactory/deb noble main" \
       > /etc/apt/sources.list.d/adoptium.list \
    && apt-get update && apt-get install -y --no-install-recommends temurin-21-jdk \
    && rm -rf /var/lib/apt/lists/*

# Go 1.26
RUN curl -fsSL https://go.dev/dl/go1.26.0.linux-amd64.tar.gz -o /tmp/go.tgz \
    && tar -C /usr/local -xzf /tmp/go.tgz && rm /tmp/go.tgz \
    && go version

# Android command-line tools + pinned packages
RUN mkdir -p $ANDROID_HOME/cmdline-tools \
    && curl -fsSL https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip -o /tmp/cmdtools.zip \
    && unzip -q /tmp/cmdtools.zip -d $ANDROID_HOME/cmdline-tools \
    && mv $ANDROID_HOME/cmdline-tools/cmdline-tools $ANDROID_HOME/cmdline-tools/latest \
    && rm /tmp/cmdtools.zip \
    && yes | sdkmanager --licenses > /dev/null \
    && sdkmanager "platforms;android-36" "build-tools;35.0.0" "cmake;3.22.1" "ndk;$NDK_VERSION" "platform-tools" \
    && rm -rf $ANDROID_HOME/.temp

# gomobile/gobind used by scripts/android/build-natives.sh
RUN GOTOOLCHAIN=auto go install golang.org/x/mobile/cmd/gomobile@latest \
    && GOTOOLCHAIN=auto go install golang.org/x/mobile/cmd/gobind@latest \
    && chmod -R a+rwX /root/go /opt/android-sdk

WORKDIR /workspace
