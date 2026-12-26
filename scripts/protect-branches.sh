#!/usr/bin/env bash
# Run once as the owner after publishing develop and opening the setup PR.
set -euo pipefail
repo=repos/alpha-minus/game-twin
[[ $(gh api user --jq .login) == alpha-minus ]] || exit 1
[[ $(gh api "$repo" --jq '.owner.type == "User" and .permissions.admin and (.private == false)') == true ]] || exit 1
for path in collaborators invitations keys; do
  entries=$(gh api --paginate "$repo/$path" --jq '.[] | select((.login // "") != "alpha-minus" and .read_only != true) | .id')
  if [[ -n $entries ]]; then
    echo "Review $path IDs before proceeding: $entries" >&2
    exit 1
  fi
done
existing=$(gh api --paginate "$repo/rulesets" --jq '.[] | select(.name == "Game Twin protected branches") | .id')
[[ -z $existing ]] || { echo "Ruleset already exists ($existing). Inspect it before changing it."; exit 1; }
gh api "$repo/branches/develop" --silent
gh api -X PUT "$repo/actions/permissions/workflow" -f default_workflow_permissions=read -F can_approve_pull_request_reviews=false
gh api -X POST "$repo/rulesets" --input - --jq '.id, .enforcement' <<'JSON'
{
  "name": "Game Twin protected branches",
  "target": "branch",
  "enforcement": "active",
  "bypass_actors": [],
  "conditions": {"ref_name":{"include":["refs/heads/main","refs/heads/develop"],"exclude":[]}},
  "rules": [
    {"type":"deletion"},
    {"type":"non_fast_forward"},
    {"type":"pull_request","parameters":{
      "required_approving_review_count":0,
      "dismiss_stale_reviews_on_push":false,
      "require_code_owner_review":false,
      "require_last_push_approval":false,
      "required_review_thread_resolution":true
    }},
    {"type":"required_status_checks","parameters":{
      "strict_required_status_checks_policy":true,
      "required_status_checks":[{"context":"Android build and tests","integration_id":15368}]
    }}
  ]
}
JSON
for branch in main develop; do
  gh api "$repo/rules/branches/$branch" --jq '.[].type'
done
