pipeline {
    agent any

    options {
        timestamps()
    }

    parameters {
        choice(name: 'SUITE', choices: ['all', 'ui', 'api'], description: 'Which Gherkin scenarios to execute')
        choice(name: 'BROWSER', choices: ['chromium', 'firefox', 'webkit'], description: 'Browser for UI scenarios')
        booleanParam(name: 'HEADED', defaultValue: false, description: 'Run browser visibly (requires a display)')
    }

    stages {
        stage('Install Playwright browser') {
            when {
                expression { params.SUITE != 'api' }
            }
            steps {
                sh './mvnw exec:java -Dexec.mainClass=com.microsoft.playwright.CLI -Dexec.args="install $BROWSER"'
            }
        }

        stage('Run acceptance tests') {
            steps {
                script {
                    def headedOption = params.HEADED ? '--headed' : ''
                    sh "./run-tests.sh --suite '${params.SUITE}' --browser '${params.BROWSER}' ${headedOption}"
                }
            }
        }
    }

    post {
        always {
            junit allowEmptyResults: true, testResults: 'target/surefire-reports/*.xml'
            archiveArtifacts allowEmptyArchive: true, artifacts: 'target/cucumber-reports/**'
            publishHTML(target: [
                allowMissing: true,
                alwaysLinkToLastBuild: true,
                keepAll: true,
                reportDir: 'target/cucumber-reports',
                reportFiles: 'cucumber.html',
                reportName: 'GeoCloud Cucumber Report'
            ])
        }
    }
}
