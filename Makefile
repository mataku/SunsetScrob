.PHONY: generate_compose_reports prepare_release_notes

generate_compose_reports:
	./gradlew clean assembleDebug -PcomposeCompilerReports=true --no-build-cache

regenerate_golden_images:
	./gradlew recordRoborazziJvm -q --no-configuration-cache -PonlyScreenshotTest=true

prepare_release_notes:
	bash scripts/prepare_release_notes.sh
