(function () {
    'use strict';

    var refreshLink = document.getElementById('refreshLink');

    if (refreshLink) {
        refreshLink.remove();
    }

    var config = document.getElementById('uploadStatusConfig');

    if (!config) {
        return;
    }

    var statusUrl =
        config.getAttribute('data-status-url');

    var refreshIntervalMs =
        parseInt(
            config.getAttribute('data-refresh-interval-ms'),
            10
        );

    var maxPollDurationMs =
        parseInt(
            config.getAttribute('data-max-poll-ms'),
            10
        );

    var timeoutUrl =
        config.getAttribute('data-timeout-url');

    var isFinal =
        config.getAttribute('data-is-final') === 'true';

    var pollStartedAt =
        Date.now();

    function scheduleNextCheck() {
        if (Date.now() - pollStartedAt >= maxPollDurationMs) {
            window.location.href = timeoutUrl;
            return;
        }

        window.setTimeout(
            checkUploadStatus,
            refreshIntervalMs
        );
    }

    function checkUploadStatus() {
        fetch(statusUrl)
            .then(function (response) {
                if (!response.ok) {
                    throw new Error('Unable to retrieve upload status');
                }

                return response.json();
            })
            .then(function (data) {
                if (data.redirectUrl) {
                    window.location.href = data.redirectUrl;
                    return;
                }

                if (data.isFinal) {
                    window.location.reload();
                    return;
                }

                scheduleNextCheck();
            })
            .catch(function () {
                scheduleNextCheck();
            });
    }

    if (!isFinal) {
        window.setTimeout(
            checkUploadStatus,
            refreshIntervalMs
        );
    }
})();