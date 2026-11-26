# Environnement frontend AGIL

Référence du 26 novembre 2026. L’environnement ci-dessous a été contrôlé sur Windows pour le lot frontend. Les règles d’approbation et de responsabilité figurent dans [AGENTS.md](../../AGENTS.md).

## Versions vérifiées

| Outil | Version sur le poste de référence |
| --- | --- |
| Windows | Windows 11 Pro 26H2, build 26300.9974 |
| PowerShell | 7.6.9, avec politique d’exécution effective `RemoteSigned` |
| Git | 2.55.0.windows.5 |
| Node.js et npm | 24.19.0 et 11.17.0 |
| uv et Python géré | 0.13.8 et 3.12.16 |
| Codex CLI | 0.172.0 |
| Spec Kit et PyYAML dans son environnement uv | 1.4.5 et 6.0.4 |
| BMAD Method, Core et BMM | 6.12.4 |

## Vérifications sur un autre poste

1. Lorsque l’outillage partagé est publié, ouvrir le checkout autorisé pour son lot. Pour le lot frontend, vérifier `feature/frontend` et le dépôt `IbrahimAyedi/agil-gestion-presences` avant toute action. Vérifier aussi la présence de `.agents/skills/`, `.specify/` et `_bmad/config.toml`.
2. Ouvrir PowerShell 7 (`pwsh`). Les six scripts Spec Kit ont été validés par l’analyseur sous PowerShell 7. L’exécution complète sous Windows PowerShell 5.1 reste à vérifier.
3. Comparer les versions locales au tableau et découvrir les deux interpréteurs avec les commandes ci-dessous. Si un outil, un interpréteur ou un module manque, signaler la différence et faire approuver la mise en place avant d’exécuter un workflow.

```powershell
git --no-optional-locks status --short --branch
git branch --show-current
git --version
$PSVersionTable.PSVersion
Get-ExecutionPolicy
node --version
npm.cmd --version
uv --version
codex --version
Get-Command specify
```

## Spec Kit dans PowerShell 7

Le lanceur `specify.exe` pointe vers `specify-cli\Scripts\python.exe` sous le répertoire renvoyé par `uv tool dir`. La commande `python` du poste de référence lance Python 3.8.10. En l’absence d’un override valide, `common.ps1` cherche `python3` avant `python` et `py -3`. `python3` correspond à un alias Windows sur ce poste. Le Python uv autonome fournit `tomllib`. L’environnement dédié à Spec Kit fournit aussi PyYAML.

Depuis la racine, dans le terminal qui exécutera les helpers, utiliser l’override de processus `SPECKIT_PYTHON_EXECUTABLE`. L’override a priorité sur `SPECKIT_PYTHON` et sa sélection est conditionnée à la détection de Python 3 et à l’import de `yaml`. Fermer le terminal termine la portée de la variable.

```powershell
$specKitToolDir = uv tool dir
if ($LASTEXITCODE -ne 0) { throw 'uv tool dir failed.' }
$specKitPython = Join-Path $specKitToolDir 'specify-cli\Scripts\python.exe'
if (-not (Test-Path -LiteralPath $specKitPython -PathType Leaf)) {
    throw 'The Spec Kit Python interpreter is missing.'
}
& $specKitPython -IB -c 'import argparse, base64, csv, json, pathlib, re, sys, tempfile, tomllib, typing, unicodedata, yaml; assert sys.version_info[:2] == (3, 12); print(sys.version.split()[0], yaml.__version__)'
if ($LASTEXITCODE -ne 0) { throw 'Spec Kit Python or PyYAML verification failed.' }
$env:SPECKIT_PYTHON_EXECUTABLE = $specKitPython
& .\.specify\scripts\powershell\resolve-template.ps1 spec-template -Json
```

Le contrôle final lit le modèle livré. La Phase 01 a également composé un modèle fictif dans un répertoire temporaire via le helper Python, ce qui a vérifié l’usage effectif de l’override et de PyYAML.

Après approbation de chaque étape, invoquer séparément les skills `$speckit-constitution`, `$speckit-specify`, `$speckit-clarify` si nécessaire, `$speckit-plan` et `$speckit-tasks`. Utiliser `$speckit-analyze` pour le contrôle transversal, puis `$speckit-implement` et, si nécessaire, `$speckit-converge` après autorisation d’implémentation. Conserver `feature/frontend` et utiliser le dossier `specs/…` convenu. Le pointeur `.specify/feature.json` est propre au checkout. Garder l’extension Git inactive et invoquer les étapes séparément pour permettre la validation de `tasks.md` avant l’implémentation.

## BMAD via uv

Pour un contrôle sans réseau ni installation, découvrir le Python 3.12 géré par uv et le passer explicitement à `uv run`. La commande suivante lit une seule clé partageable et évite d’afficher le profil fusionné.

```powershell
$bmadPython = uv python find --managed-python --offline --no-python-downloads --no-project --no-cache 3.12
if ($LASTEXITCODE -ne 0 -or -not $bmadPython) {
    throw 'An installed uv-managed Python 3.12 is required.'
}
& $bmadPython -IB -c 'import sys, tomllib; assert sys.version_info[:2] == (3, 12); print(sys.version.split()[0])'
if ($LASTEXITCODE -ne 0) { throw 'BMAD Python verification failed.' }
$projectRoot = (Get-Location).ProviderPath
uv run --offline --no-cache --no-python-downloads --no-config --no-project --python $bmadPython $bmadPython -B .\_bmad\scripts\resolve_config.py --project-root $projectRoot --key modules.bmm.planning_artifacts
if ($LASTEXITCODE -ne 0) { throw 'BMAD configuration verification failed.' }
```

Cette forme a validé `resolve_config.py` et `resolve_customization.py`. Le chargement de `render_skill.py` a été vérifié avec `--help`. Dans le bac à sable de l’audit, `uv run --script` a échoué au lancement de son processus Python enfant, d’où l’appel explicite à l’exécutable ci-dessus.

Après approbation du périmètre, utiliser les skills BMAD à la demande pour l’analyse produit, l’UX, les propositions d’architecture frontend et les revues ciblées. Sélectionner le brief ou PRD approuvé, les documents UX et les décisions approuvées comme sources de la spécification Spec Kit. La gouvernance du projet interdit de lancer les workflows de build automatique.

## Profils locaux et dépôt public

- Le résolveur BMAD requiert le `_bmad/config.toml` partagé. Il applique ensuite, si présents, `_bmad/config.user.toml`, `_bmad/custom/config.toml` et `_bmad/custom/config.user.toml`. Les préférences personnelles doivent rester dans des fichiers `*.user.toml` locaux. Limiter les diagnostics à des clés partageables.
- Un test sur une configuration partagée seule a confirmé que le résolveur fonctionne avec ses valeurs neutres, sans profil ni YAML de module. Un clone disposant des helpers et du TOML partagé n’a donc pas besoin de régénérer ces fichiers pour ce contrôle. Pour retrouver ses préférences, chaque développeur peut recréer un profil local. La reproductibilité d’une réparation ou d’une réinstallation BMAD complète reste à vérifier.
- Le manifeste BMAD référence `_bmad/config.user.toml`, `_bmad/core/config.yaml` et `_bmad/bmm/config.yaml`, désormais ignorés, ainsi que cinq caches `.pyc` absents. Les deux YAML contiennent des réglages personnels. Les manifestes sont restés intacts. Leur traitement avant publication de l’outillage doit être validé par l’équipe.
- `.gitignore` protège les profils, caches, environnements, dépendances, sorties de build, clés, fichiers d’authentification et réglages locaux des agents. Les exemples `.env.example` peuvent être partagés avec des valeurs fictives. Les règles imbriquées de Spec Kit et BMAD restent actives.
- `_bmad-output/` reste local. Les livrables approuvés peuvent être publiés, après vérification du contenu, sous un chemin documentaire partagé convenu avec l’équipe. Utiliser uniquement des données étudiantes fictives.

Contrôle de lecture avant publication depuis la racine du dépôt. Les chemins fictifs servent à vérifier la règle sans créer de fichier.

```powershell
git check-ignore -v --no-index -- _bmad/config.user.toml _bmad/core/config.yaml _bmad/bmm/config.yaml .specify/feature.json .env.local
git --no-optional-locks status --short --branch --ignored
```

## Avertissements ouverts

- La version exacte de `glob` résolue lors de l’installation BMAD reste non vérifiée. Le manifeste amont de BMAD 6.12.4 indique la plage `^11.0.3`. Conserver le journal de l’installation s’il est disponible.
- Les contrôles ont couvert les helpers et la présence des skills. L’exécution des workflows de génération et d’implémentation, ainsi que l’installation sur un deuxième poste, restent à vérifier après approbation.
