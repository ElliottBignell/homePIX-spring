
async function doButtons(ids) {

    var keywordSet = new Set();

    for (const id of ids ) {
        await Promise.all(ids.map(id => setHiddenKeywordTags(keywordSet, id)));
    }

    var keywordList = Array.from(keywordSet).sort(function (a, b) {
        return a.localeCompare(b, undefined, { sensitivity: 'base' });
    });

    var container = $('#existing_keywords').empty();

    console.log("Get the keywords list here");
    console.log(keywordList);

    keywordList.forEach(function (kw) {

        $('<button>')
            .attr('type', 'button')
            .addClass('keywordfont')
            .attr('data-keyword', kw)          // safer than embedding in an onClick string
            .text(kw + ' ')
            .append($('<i>').addClass('glyphicon glyphicon-remove'))
            .on('click', function () {
                remove_keyword(ids.join(), kw);
            })
            .appendTo(container);
    });
}

async function refreshKeywordButtons(results) {

    var ids = $('figure.selected').map(function () {
        return this.id.replace(/^figure-/, '');
    }).get();

    var keywordSet = new Set();

    // Fire all requests in parallel and wait for all of them
    await Promise.all(ids.map(id => setHiddenKeywordTags(keywordSet, id)));

    // Now pull keywords out of the DOM (kwEl.innerHTML was set by the ajax handlers)
    document.querySelectorAll('figure.selected').forEach(function (figure) {
        var kwEl = figure.querySelector('[id^="file-keywords-"]');
        if (!kwEl) return;
        kwEl.textContent.split(',')
            .map(s => s.trim())
            .filter(Boolean)
            .forEach(kw => keywordSet.add(kw));
    });

    var keywordList = Array.from(keywordSet).sort(function (a, b) {
        return a.localeCompare(b, undefined, {sensitivity: 'base'});
    });

    var container = $('#existing_keywords').empty();

    keywordList.forEach(function (kw) {
        $('<button>')
            .attr('type', 'button')
            .addClass('keywordfont')
            .attr('data-keyword', kw)
            .text(kw + ' ')
            .append($('<i>').addClass('glyphicon glyphicon-remove'))
            .on('click', function () {
                remove_keyword(ids.join(','), kw);
            })
            .appendTo(container);
    });
}

function remove_keyword(csv, kw) {

    var token = $("meta[name='_csrf']").attr("content");
    var header = $("meta[name='_csrf_header']").attr("content");

    console.log(csv + ", " + kw);
    $.ajax({
        type: 'POST',
        url: '/api/keywords/remove/' + csv,
        contentType: 'application/json', // Specify JSON content
        data: JSON.stringify({'vocabulary': kw}), // Convert data to JSON string
        beforeSend: function (xhr) {
            xhr.setRequestHeader(header, token);
        },
        success: function (results) {

            var pic_ids = $('figure.selected')
                .map(function () {
                    return this.id.replace(/^figure-/, '');
                })
                .get();

            refreshKeywordButtons(results).then(r => console.log(results));
        }
    });
}

function setHiddenKeywordTags(keywordSet, id) {
    var token = $("meta[name='_csrf']").attr("content");
    var header = $("meta[name='_csrf_header']").attr("content");

    return $.ajax({                       // <-- return the jqXHR so it can be awaited
        method: 'GET',
        url: '/api/keywords/get/' + id,
        contentType: 'application/json',
        beforeSend: function (xhr) {
            xhr.setRequestHeader(header, token);
        },
        success: function (results) {
            var str = "file-keywords-" + id;
            var kwEl = document.querySelector(`[id=${CSS.escape(str)}]`);
            if (!kwEl) return;
            kwEl.innerHTML = results;

            results.split(',')
                .map(s => s.trim())
                .filter(Boolean)
                .forEach(kw => keywordSet.add(kw));   // forEach, not for...in
        }
    });
}

$(document).ready(function() {

    $('#leftSelect').change(function () {
        var selectedValue = $(this).val();
        var otherValue = $('#rightSelect').val();
        // Navigate to a new URL using the selected value
        window.location.href = '/organise/' + encodeURIComponent(selectedValue) + '/' + encodeURIComponent(otherValue);
    });

    $('#rightSelect').change(function () {
        var selectedValue = $(this).val();
        var otherValue = $('#leftSelect').val();
        // Navigate to a new URL using the selected value
        window.location.href = '/organise/' + encodeURIComponent(otherValue) + '/' + encodeURIComponent(selectedValue);
    });

    $('figure').click(function () {

        // Toggle 'selected' class on the clicked figure
        $(this).toggleClass('selected');

        // Remove 'active' class from all figures and add 'inactive'
        $('figure').removeClass('active').addClass('inactive');

        // Add 'active' class to the last clicked figure and remove 'inactive'
        $(this).addClass('active').removeClass('inactive');

        var ids = $('figure.selected').map(function () {
            return this.id.replace(/^figure-/, '');
        }).get();

        doButtons(ids).then(r => {
            console.log(ids)
        });
    });

    $('#moveBtn').click(function () {

        // Initialize an array to hold the numerical IDs
        var numericalIds = [];

        // Get all figures with the 'selected' class
        var selectedFigures = $('figure.selected');

        // Process each selected figure to extract the numerical ID
        selectedFigures.each(function () {
            // Split the ID by hyphen and get the second part (the numerical ID)
            var figureIdParts = $(this).attr('id').split('-');
            var numericalId = figureIdParts[1]; // Assuming the ID format is always 'figure-12345'

            // Add the numerical ID to the array
            numericalIds.push(numericalId);
        });

        // Join the array of numerical IDs into a comma-delimited string
        var idsString = numericalIds.join(',');

        // Now you have a comma-delimited string of all selected numerical IDs
        console.log(idsString);

        // Model attributes injected directly into JavaScript
        var leftFolder = /*[[${leftFolder}]]*/ 'defaultLeftFolder';
        var rightFolder = /*[[${rightFolder}]]*/ 'defaultRightFolder';

        movePicture(idsString, leftFolder.name, rightFolder.name);
    });
});
