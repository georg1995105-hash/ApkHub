#!/usr/bin/env bash
set -euo pipefail
if [[ "$1" == source ]]; then
  git merge-base --is-ancestor "$CANDIDATE_SOURCE" HEAD
  while IFS= read -r f; do
    case "$f" in .github/workflows/center-acceptance.yml|scripts/center_device_proof.py|scripts/verify_center_candidate.sh|scripts/center_release_identity.py|scripts/test_center_release_identity.py) ;; *) echo "Unexpected application/source change: $f"; exit 1 ;; esac
  done < <(git diff --name-only "$CANDIDATE_SOURCE" HEAD)
  gh api "repos/$GITHUB_REPOSITORY/actions/runs/$CANDIDATE_RUN" | jq -e --arg source "$CANDIDATE_SOURCE" '.conclusion=="success" and .head_sha==$source and .head_branch=="main" and .event=="workflow_dispatch" and .path==".github/workflows/signed-apk.yml"'
else
  (cd signed && sha256sum --strict -c SHA256SUMS.txt)
  python3 - <<'PY'
import json,os,pathlib
p=json.loads(pathlib.Path('signed/identity.json').read_text())
assert p=={'packageName':'com.apkhub.app','versionCode':int(os.environ['CODE']),'versionName':os.environ['VERSION'],'certificateSha256':os.environ['CERT'],'sourceSha':os.environ['CANDIDATE_SOURCE'],'runId':os.environ['CANDIDATE_RUN']},p
assert pathlib.Path('signed/certificate-sha256.txt').read_text().strip()==os.environ['CERT']
PY
  tools="$ANDROID_HOME/build-tools/35.0.0"
  if [ ! -x "$tools/apksigner" ]; then "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" --install 'build-tools;35.0.0'; fi
  "$tools/zipalign" -c -P 16 4 signed/phantom-center.apk
  "$tools/apksigner" verify --print-certs signed/phantom-center.apk | grep -Fx "Signer #1 certificate SHA-256 digest: $CERT"
  "$tools/aapt2" dump badging signed/phantom-center.apk > "$RUNNER_TEMP/center-badging.txt"
  grep -F "package: name='com.apkhub.app' versionCode='$CODE' versionName='$VERSION'" "$RUNNER_TEMP/center-badging.txt"
  ! grep -q application-debuggable "$RUNNER_TEMP/center-badging.txt"
fi
