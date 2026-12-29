#!/bin/bash
# Reproduce the original model and its offline Java voice package (Linux build host).
set -euo pipefail
cd "$(dirname "$0")/.."
PYTHON=${PYTHON:-python3}
"$PYTHON" -m venv .venv
.venv/bin/pip install --index-url https://download.pytorch.org/whl/cpu torch==2.3.1
.venv/bin/pip install numpy==1.26.4 scipy==1.14.1 librosa==0.10.2.post1 numba==0.61.2 onnx==1.17.0 onnxruntime==1.20.1 ml-dtypes==0.5.1 'protobuf<6'
mkdir -p model-src model-pack/accent model-pack/licenses
if [ ! -d model-src/dialogs/.git ]; then GIT_LFS_SKIP_SMUDGE=1 git clone https://huggingface.co/frappuccino/dialogs-ru-vits2 model-src/dialogs; fi
git -C model-src/dialogs checkout 72b3253b8e3dabc75fcaf1efcce1b83c2b4c52bb
curl --fail --location --retry 2 -o model-src/dialogs/averaged_G_615000.pth https://huggingface.co/frappuccino/dialogs-ru-vits2/resolve/72b3253b8e3dabc75fcaf1efcce1b83c2b4c52bb/averaged_G_615000.pth
.venv/bin/python tools/export_dialogs.py model-src/dialogs model-pack
base='https://huggingface.co/ruaccent/accentuator/resolve/b78ae5ea1e62beaf138bed1865cd8c3b0b5ca855'
for f in dictionary/accents.json.gz dictionary/omographs.json.gz dictionary/yo_words.json.gz dictionary/yo_homographs.json.gz nn/nn_accent/model.onnx nn/nn_accent/config.json nn/nn_accent/vocab.txt nn/nn_omograph/tiny/model.onnx nn/nn_omograph/tiny/tokenizer.json nn/nn_omograph/tiny/config.json nn/nn_omograph/tiny/vocab.txt nn/nn_omograph/tiny/added_tokens.json nn/nn_yo_homograph_resolver/model.onnx nn/nn_yo_homograph_resolver/tokenizer.json nn/nn_yo_homograph_resolver/config.json nn/nn_stress_usage_predictor/model.onnx nn/nn_stress_usage_predictor/tokenizer.json nn/nn_stress_usage_predictor/config.json; do mkdir -p "model-pack/accent/$(dirname "$f")"; curl -fsSL --retry 2 -o "model-pack/accent/$f" "$base/$f"; done
.venv/bin/python tools/build_accent_index.py
curl -fsSL 'https://huggingface.co/datasets/langswap/dialogs-ru-emotional-conversations/resolve/main/LICENSE.md' -o model-pack/licenses/Dialogues-OpenRAIL.md
curl -fsSL 'https://raw.githubusercontent.com/Den4ikAI/ruaccent/master/LICENSE' -o model-pack/licenses/RUAccent-MIT.txt
cp model-src/dialogs/README.md model-pack/licenses/Dialogs-model-card.md
.venv/bin/python tools/package_voicepack.py
