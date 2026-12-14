.DEFAULT_GOAL := build
SHELL := /bin/bash
VERSION = $(shell sed -n 's/^\#\# //p' CHANGELOG.md | head -1)

.PHONY: build test test-build docs comments lint lint-fix format install install-tools release publish publish-local publish-check

install-tools:
	python3 -m pip install --quiet --upgrade git+https://github.com/botforge-pro/commentcensor.git

comments:
	commentcensor .

test:
	./gradlew test

test-build:
	./gradlew compileTestKotlin

docs:
	./gradlew dokkaGeneratePublicationHtml

# detekt reports code it could not compile only as a line in its output and still passes,
# so it runs every time, never from the cache, and that line fails the lint.
lint: comments
	./gradlew ktlintCheck
	mkdir -p build
	set -o pipefail; ./gradlew detektMain --rerun detektTest --rerun 2>&1 | tee build/detekt.log
	! grep "compiler errors found during analysis" build/detekt.log

lint-fix:
	./gradlew ktlintFormat

format: lint-fix

install:
	$(MAKE) install-tools
	./gradlew --version

build: lint test-build test docs
	./gradlew assemble

release:
	gh workflow run release.yml --repo apakabarlabs/workcorpus-kotlin --ref main -f version=$(VERSION)

publish:
	@test -n "$(CI)" || { echo "publish runs in the release workflow, not locally" >&2; exit 1; }
	./gradlew publishAndReleaseToMavenCentral

publish-local:
	./gradlew publishToMavenLocal -PunsignedLocalPublish

publish-check:
	./gradlew publishToMavenLocal
