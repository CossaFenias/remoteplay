# Read-only checks for the M0.1 event and permission boundaries.
require "yaml"

files = Dir[".github/workflows/*.{yaml,yml}"].sort
abort "Review new workflows before enabling them" unless files.map { |p| File.basename(p) } == %w[build.yml checks.yml]
build, checks = files.map do |path|
  flow = YAML.safe_load_file(path)
  abort "Expected read-only access in #{path}" unless flow["permissions"] == { "contents" => "read" }
  flow.fetch("jobs").each_value do |job|
    abort "Unexpected job permissions" if job.key?("permissions")
    job.fetch("steps").each do |step|
      next unless step["uses"]
      abort "Unpinned action" unless step["uses"].match?(%r{\Aactions/[a-z-]+@[0-9a-f]{40}\z})
    end
  end
  flow
end

abort "Unexpected branch trigger" unless checks["on"] == { "push" => { "branches" => ["**"] } }
abort "Unexpected branch job" unless checks["jobs"].keys == ["metadata"]
metadata = checks["jobs"]["metadata"]
abort "Unexpected checks runner" unless metadata["runs-on"] == "ubuntu-24.04"
steps = metadata["steps"]
abort "Checkout only" unless steps.filter_map { |s| s["uses"] }.map { |s| s.split("@").first } == ["actions/checkout"]
expected = ["python3 -B scripts/check_project.py", "ruby scripts/check_workflows.rb"]
abort "Unexpected branch command" unless steps.filter_map { |s| s["run"] } == expected

abort "Build trigger" unless build.fetch("on").keys.sort == %w[workflow_call workflow_dispatch]
build["on"].each_value do |event|
  abort "Cold build required by default" unless event.dig("inputs", "cold", "default") == true
end
runners = build.fetch("jobs").transform_values { |job| job["runs-on"] }
abort "Unexpected build runners" unless runners == { "core" => "ubuntu-24.04", "windows" => "windows-2022", "android" => "ubuntu-24.04" }
puts "Branch commands, Actions pins, hosted runners and manual defaults verified."
