# GitHub-hosted Windows runner only. No package manager or system install.
$ErrorActionPreference = 'Stop'
if ($env:GITHUB_ACTIONS -ne 'true' -or $env:RUNNER_ENVIRONMENT -ne 'github-hosted') { throw 'Hosted runner required' }
New-Item -ItemType Directory -Force target/opus | Out-Null
$archive = 'target/opus/source.tar.gz'
Invoke-WebRequest 'https://downloads.xiph.org/releases/opus/opus-1.5.2.tar.gz' -OutFile $archive -MaximumRetryCount 3
if ((Get-FileHash $archive).Hash -ne '65c1d2f78b9f2fb20082c38cbe47c951ad5839345876e46941612ee87f9a7ce1') { throw 'Opus digest mismatch' }
tar -xzf $archive -C target/opus
if ($LASTEXITCODE) { throw 'Opus archive' }
cmake -S target/opus/opus-1.5.2 -B target/opus/build -G 'Visual Studio 17 2022' -A x64 -DBUILD_SHARED_LIBS=OFF -DOPUS_BUILD_TESTING=OFF -DOPUS_BUILD_PROGRAMS=OFF -DCMAKE_POLICY_VERSION_MINIMUM=3.5
if ($LASTEXITCODE) { throw 'Opus configure' }
cmake --build target/opus/build --target opus --config Release --parallel 4
if ($LASTEXITCODE) { throw 'Opus build' }
Copy-Item target/opus/opus-1.5.2/COPYING target/opus/Opus-COPYING.txt
