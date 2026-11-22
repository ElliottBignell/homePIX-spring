$(document).ready(function() {

$('#leftSelect').change(function() {
    var selectedValue = $(this).val();
    var otherValue = $('#rightSelect').val();
    // Navigate to a new URL using the selected value
    window.location.href = '/organise/' + encodeURIComponent(selectedValue) + '/' + encodeURIComponent(otherValue);
});

$('#rightSelect').change(function() {
    var selectedValue = $(this).val();
    var otherValue = $('#leftSelect').val();
    // Navigate to a new URL using the selected value
    window.location.href = '/organise/' + encodeURIComponent(otherValue) + '/' + encodeURIComponent(selectedValue);
});

$('figure').click(function() {

    // Toggle 'selected' class on the clicked figure
    $(this).toggleClass('selected');

    // Remove 'active' class from all figures and add 'inactive'
    $('figure').removeClass('active').addClass('inactive');

    // Add 'active' class to the last clicked figure and remove 'inactive'
    $(this).addClass('active').removeClass('inactive');

    var titles = new Set();

    document.querySelectorAll('figure.selected').forEach(function (figure) {
        var titleEl = figure.querySelector('[id^="file-title-"]');
        var title = titleEl ? titleEl.textContent.trim() : '';
        if (title) {
            titles.add(title);
        }
    });

    // Set preserves insertion order; sort into a new array for alphabetical order
    var sorted = Array.from(titles).sort(function (a, b) {
        return a.localeCompare(b, undefined, { sensitivity: 'base' });
    });

    $('#title').val(sorted.join('\n'));

    var ids = new Set();

    document.querySelectorAll('figure.selected').forEach(function (figure) {
        var idEl = figure.querySelector('[id^="file-id-"]');
        var id = idEl ? idEl.textContent.trim() : '';
        if (id) {
            ids.add(id);
        }
    });

    console.log(ids);
    var csv = [...ids].join(',');

    var keywordSet = new Set();

    document.querySelectorAll('figure.selected').forEach(function (figure) {
        var kwEl = figure.querySelector('[id^="file-keywords-"]');
        if (!kwEl) return;
        kwEl.textContent.split(',')
            .map(function (s) { return s.trim(); })
            .filter(Boolean)
            .forEach(function (kw) { keywordSet.add(kw); });
    });

    var keywordList = Array.from(keywordSet).sort(function (a, b) {
        return a.localeCompare(b, undefined, { sensitivity: 'base' });
    });

    var container = $('#existing_keywords').empty();
    keywordList.forEach(function (kw) {

        var token = $("meta[name='_csrf']").attr("content");
        var header = $("meta[name='_csrf_header']").attr("content");

        $('<button>')
            .attr('type', 'button')
            .addClass('keywordfont')
            .attr('data-keyword', kw)          // safer than embedding in an onClick string
            .text(kw + ' ')
            .append($('<i>').addClass('glyphicon glyphicon-remove'))
            .on('click', function () {

                $.ajax({
                    type: 'POST',
                    url: '/api/keywords/remove/' + csv,
                    contentType: 'application/json', // Specify JSON content
                    data: JSON.stringify({'vocabulary': kw}), // Convert data to JSON string
                    beforeSend: function (xhr) {
                        xhr.setRequestHeader(header, token);
                    },
                    success: function (results) {
                        refreshKeywordButtons(results);
                    }
                });
            })
            .appendTo(container);
        });
    });
});

$('#moveBtn').click(function() {

  // Initialize an array to hold the numerical IDs
  var numericalIds = [];

  // Get all figures with the 'selected' class
  var selectedFigures = $('figure.selected');

  // Process each selected figure to extract the numerical ID
  selectedFigures.each(function() {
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

function refreshKeywordButtons(results) {

    var str = '';
    var keywords = '';

    $.each(results, function (index, keyword) {

        str += '<button onClick="remove_keyword(\''
            + keyword + '\','
            + index
            + ')" type="button" class="keywordfont" data-react-toolbox="button">\n';
        str += keyword + ' ';
        keywords += keyword + ',';
        str += '<i class="glyphicon glyphicon-remove"></i>\n';
        str += '</button>\n';
    });

    $('#existing_keywords').html(str);
}
