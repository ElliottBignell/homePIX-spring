var currentIndex   = -1;
var isCtrlPressed  = false;
var isShiftPressed = false;
var allFigures = [];
var allVocabulary = new Set();
const STORAGE_KEY = 'keywordVocabulary';


document.addEventListener("DOMContentLoaded", function() {

    // Get all figure elements
    var figures = document.querySelectorAll("figure img");

    // Iterate over each figure
    figures.forEach(function(figure) {

        // Add keydown event listener
        figure.addEventListener("keydown", function(event) {

            // Check if the key pressed is the "Delete" key
            if (event.key === "Delete") {

                // Trigger your delete event or function here
                // For example, you can call a function to delete the figure
                deleteFigure( getSelectedFigureIDs() );
            }
        });
    });

    // Function to delete the figure
    function deleteFigure(figures) {

        console.log(figures);

        $.ajax({

            url: '/organise/delete/' + figures,
            method: 'GET',
            dataType: 'text',
            success: function(response) {

                if (response === 'Deleted successfully') {

                    console.log(response);

                    // Split the comma-separated list of IDs
                    var idArray = figures.split(',');

                    // Iterate over each ID
                    idArray.forEach(function(id) {

                        // Construct the figure ID
                        var figureId = 'figure-' + id.trim();

                        console.log(figureId);

                        // Get the element by ID
                        var element = document.getElementById(figureId);

                        // If element exists, remove it from the DOM
                        if (element) {
                            element.remove();
                        }
                    });
                } else {
                    // Handle other success cases if needed
                }
            },
            error: function(error) {
                console.error('Error:', error);
            }
        });
    }

    var keywordSet = new Set();

    // Iterate over each figure
    figures.forEach(function(figure) {

        // Add click event listener
        figure.addEventListener("click", function(event) {

            // Get the ID of the clicked figure
            var figureId = figure.id.replace("picture", "");

            // Get the src and data-src properties of the clicked img
            var src = figure.getAttribute("src");
            var dataSrc = figure.getAttribute("data-src");

            // Remove "/200px" from dataSrc
            dataSrc = dataSrc.replace("/200px", "");

            // Remove "_200px" from dataSrc
            dataSrc = dataSrc.replace("_200px", "");

            // Create a new img element
            var newImg = document.createElement("img");
            newImg.setAttribute("src", src);
            newImg.setAttribute("data-src", dataSrc);
            newImg.classList.add("lazyload", "imageinlist");
            newImg.setAttribute("style", "position:relative;top:0;left:0;width:75vw;height:75vh;object-fit:contain;object-position:left center;");

            setHiddenKeywordTags(keywordSet, figureId);
        });
    });
});

function getSelectedFigureIDs() {

    // Select all elements with the class "selected"
    var selectedFigures = document.querySelectorAll('.selected');

    // Array to store IDs
    var idList = [];

    // Iterate over selected elements
    selectedFigures.forEach(function(figure) {
        // Extract numeric part from ID
        var id = figure.id.split('-')[1];
        // Add ID to list
        idList.push(id);
    });

    // Convert array to comma-delimited string
    var idString = idList.join(',');

    return idString;
}

function loadVocabulary() {
    try {
        const stored = localStorage.getItem(STORAGE_KEY);
        return stored ? new Set(JSON.parse(stored)) : new Set();
    } catch (e) {
        console.warn('Could not load vocabulary:', e);
        return new Set();
    }
}

function saveVocabulary(set) {
    try {
        localStorage.setItem(STORAGE_KEY, JSON.stringify([...set]));
    } catch (e) {
        console.warn('Could not save vocabulary:', e);
    }
}

async function doTitles(ids) {

    var titleSet = new Set();

    for (const id of ids ) {

        await Promise.all(ids.map(id => {

                var element = document.getElementById("file-title-" + id);
                titleSet.add(element.textContent);

                var titleList = Array.from(titleSet).sort(function (a, b) {
                    return a.localeCompare(b, undefined, {sensitivity: 'base'});
                });

                var container = $('#title').empty();
                container.val(titleList.join("\n"))
            }
        ));
    }
}

async function doButtons(ids) {

    var keywordSet = new Set();

    for (const id of ids ) {

        await Promise.all(ids.map(id => {

                setHiddenKeywordTags(keywordSet, id);

                var keywordList = Array.from(keywordSet).sort(function (a, b) {
                    return a.localeCompare(b, undefined, {sensitivity: 'base'});
                });

                var container = $('#existing_keywords').empty();

                keywordList.forEach(function (kw) {

                    $('<button>')
                        .attr('type', 'button')
                        .addClass('keywordbtn')
                        .attr('data-keyword', kw)          // safer than embedding in an onClick string
                        .text(kw + ' ')
                        .append($('<i>').addClass('glyphicon glyphicon-remove'))
                        .on('click', function () {
                            remove_keyword(ids.join(), kw);
                        })
                        .appendTo(container);
                });
            }
        ));
    }
}

async function refreshVocabulary(vocabulary) {

    if (vocabulary) {
        allVocabulary.add(vocabulary);
        saveVocabulary(allVocabulary);   // persist on every change
    }

    const container = $('#vocabulary-history').empty();

    allVocabulary.forEach(function (kw) {
        $('<textarea>')
            .attr('type', 'button')
            .addClass('keywordfont')
            .text(kw)
            .on('click', function () {

                if (isCtrlPressed) {

                    sendKeywords(kw);
                    refreshKeywordButtons();
                }

                if (isShiftPressed) {

                    if ( allVocabulary.delete(kw)) {

                        saveVocabulary(allVocabulary);
                        refreshVocabulary();
                    }
                }
            })
            .appendTo(container);
    });
}

async function refreshKeywordButtons() {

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
            .addClass('keywordbtn')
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

            refreshKeywordButtons().then(r => console.log(results));
        }
    });
}

function setHiddenKeywordTags(keywordSet, id) {

    var token  = $("meta[name='_csrf']").attr("content");
    var header = $("meta[name='_csrf_header']").attr("content");

    // Capture the page the user is actually on, not the Ajax URL
    var currentPage = window.location.pathname + window.location.search;

    return $.ajax({
        method: 'GET',
        url: '/api/keywords/get/' + id,
        headers: {
            'X-Requested-With': 'XMLHttpRequest',
            'Accept': 'text/plain, application/json',
            [header]: token
        },
        statusCode: {
            401: function (xhr) {
                window.location.href = '/prelogin?redirectTo=' + encodeURIComponent(currentPage);
            }
        }
    }).done(function (results) {
        // results is the raw string; no JSON parsing to go wrong
        var kwEl = document.querySelector(
            `[id=${CSS.escape("file-keywords-" + id)}]`);
        if (!kwEl || typeof results !== 'string') return;

        kwEl.innerHTML = results;
        results.split(',')
            .map(s => s.trim())
            .filter(Boolean)
            .forEach(kw => keywordSet.add(kw));
    }).fail(function (xhr) {
        if (xhr.status !== 401) {
            if (xhr.status === 401) return; // already handled above
            // A redirect to /prelogin followed by XHR gives 200 + HTML, not a failure.
            // Detect it by content-type if you can't fix the server:
            console.warn('Failed to load keywords', xhr.status, xhr.statusText);
            showErrorPage(); // your graceful error page
        }
    });
}

function sendKeywords(vocabulary) {

    var pic_ids = $('figure.selected')
        .map(function () {
            return this.id.replace(/^figure-/, '');
        })
        .get();
    var token = $("meta[name='_csrf']").attr("content");
    var header = $("meta[name='_csrf_header']").attr("content");

    if (isCtrlPressed) {
        refreshVocabulary(vocabulary).then(r => console.log(r));
    }

    $.ajax({
        method: 'POST',
        url: '/api/keywords/batch/add/' + pic_ids.join(','),
        data: JSON.stringify({
            'vocabulary': vocabulary
        }),
        contentType: 'application/json',
        beforeSend: function(xhr) { xhr.setRequestHeader(header, token); },
        success: function (results) {
            refreshKeywordButtons().then(r => console.log(r));
        }
    });
}

$(document).ready(function() {

    const ta = document.getElementById('vocabulary');

    allFigures = $('figure');
    allVocabulary = loadVocabulary();

    refreshVocabulary().then(r => console.log("Getting persistent vocabulary"));

    ta.addEventListener('keydown', (e) => {
        if (e.key === 'Enter' && !e.shiftKey) {  // Shift+Enter = newline

            e.preventDefault();
            sendKeywords($("textarea#vocabulary").val());    // your handler here, e.g. submit the form
        }
    });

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

    $(document).on('click', '#clear-selection', function () {
        $('figure').removeClass('selected');
    });

    $(document).on('keydown', 'figure, textarea, button', function (event) {

        if ( event.target == document.body || event.target.nodeType == 1 )
        {
            var code = (event.keyCode ? event.keyCode : event.which);

            switch ( code ) {
            case 16: //Shift
                isShiftPressed = true;
                break;
            case 17: //Ctrl
                isCtrlPressed = true;
                break;

            case 27: //Escape
                if (isCtrlPressed) {
                    event.preventDefault();
                    $('figure').removeClass('selected');
                    refreshKeywordButtons().then(r => console.log(r));
                    $('#selected-count').text($('.selected').length + " pictures selected");
                    $("textarea#title").val("");
                    $("textarea#vocabulary").val("");
                }
                break;
            }
        }
    });

    $(document).on('keydown', function(e) {

        if ( event.target == document.body || event.target.nodeType == 1 )
        {
            var code = (event.keyCode ? event.keyCode : event.which);

            switch ( code ) {
                case 16: //Shift
                    isShiftPressed = true;
                    break;
                case 17: //Ctrl
                    isCtrlPressed = true;
                    break;

                case 27: //Escape
                    if (isCtrlPressed) {
                        event.preventDefault();
                        $('figure').removeClass('selected');
                        refreshKeywordButtons().then(r => console.log(r));
                        $('#selected-count').text($('.selected').length + " pictures selected");
                        $("textarea#title").val("");
                        $("textarea#vocabulary").val("");
                    }
                    break;
            }
        }
    });

    $(document).on('keydown', 'figure', function (event) {

        if ( event.target == document.body || event.target.nodeType == 1 )
        {
            var code = (event.keyCode ? event.keyCode : event.which);

            switch ( code ) {
                /*case 8: //Delete
                    event.preventDefault();
                    break;
                case 13: //Return
                    event.preventDefault();
                    //document.getElementById( 'piclink_' + index ).click();
                    break;
                case 35: //End
                    imgnav.navigate( count, e );
                    break;
                case 36: //Home
                    imgnav.navigate( 1, e );
                    break;
*/
                case 32: //Spacebar

                    event.preventDefault();
                    select();
                    break;

                case 'h':
                case 37: //Left
                    event.preventDefault();
                    if ( currentIndex >= 0 ) {
                        retreat( event );
                    }
                    else {
                        moveTo(0);
                    }
                    break;

                case 'l':
                case 39: //Right
                    event.preventDefault();
                    if ( currentIndex >= 0 ) {
                        advance( event );
                    }
                    else {
                        moveTo(0);
                    }
                    break;

                case 38:
                case 'k':
                    retreatY( event );
                    break;
                case 40:
                case 'j':
                    advanceY( event );
                    break;
                case 'G':
                    break;

                    /*
                case 'F': // F
                case 'f': // f

                    if ( e ) {

                        e.preventDefault();
                        $( "#find" ).focus();
                    }
                    break;

                case 114: // F3
                    e.preventDefault();
                    $( "#find" ).focus();
                    break;

                case 46: //Return

                    var ids    = get_selected_ids();
                    var url    = window.location.href
                    var params   = url.split( '?' )[ 1 ]
                    var albums = params.split( '=' );
                    var album  = albums[ albums.length - 1 ];

                    delete_ids_from_album( album, ids );

                    event.preventDefault();

                    break;

                default:
                //alert( e.which );
                */
            }
        }
    });

    $(document).on('keyup', 'figure, textarea, button', function (event) {

        var code = (event.keyCode ? event.keyCode : event.which);

        if ( event.target == document.body || event.target.nodeType == 1 )
        {
            switch ( code ) {
                /*case 13: //Return
                    event.preventDefault();
                    //document.getElementById( 'piclink_' + index ).click();
                    break;*/
                case 16: //Shift
                    isShiftPressed = false;
                    break;
                case 17: //Ctrl
                    isCtrlPressed = false;
                    break;
                default:
            }
        }
    });

    $(document).on('keyup', function (event) {

        var code = (event.keyCode ? event.keyCode : event.which);

        switch ( code ) {
            case 16: //Shift
                isShiftPressed = false;
                break;
            case 17: //Ctrl
                isCtrlPressed = false;
                break;
            default:
        }
    });

    function advance( evtobj )
    {
        moveTo( currentIndex + 1 );
    }

    function retreat( evtobj )
    {
        moveTo( currentIndex - 1 );
    }

    function moveTo( index )
    {
        var oldFigure = allFigures[currentIndex];

        if ( oldFigure ) { // Element exists
            $( oldFigure ).removeClass( "active" );
            $('#selected-count').text($('.selected').length + " pictures selected");
        }

        currentIndex = index;
        var newFigure = allFigures[currentIndex];

        if ( newFigure ) { // Element exists
            $( newFigure ).addClass( "active" );
            $('#selected-count').text($('.selected').length + " pictures selected");
        }

        if (isShiftPressed) {
            $( newFigure ).addClass( "selected" );
        }
    }

    function select()
    {
        var $figure = $( allFigures[currentIndex] );

        if ( $figure.length ) {
            $figure.toggleClass( "selected" );
            $('#selected-count').text($('.selected').length + " pictures selected");
        }
    }

    $(document).on('click', 'figure', function () {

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

        doTitles(ids).then(r => {
            console.log("Titles")
        });

        if (isCtrlPressed) {
            console.log("Ctrl-click");
        }

        var start = currentIndex;

        var selected = $('.active');
        $('#selected-count').text(selected.length + " pictures selected");
        currentIndex = selected[0].tabIndex;

        if (isShiftPressed) {
            console.log("Shift-click");

            var end = currentIndex;
            var increment = end > start ? 1 : -1;

            for (var n = start; n != end; n += increment) {

                var figure = allFigures[n];
                $( figure ).addClass( "selected" );
            }
        }

        $('#selected-count').text($('.selected').length + " pictures selected");
        refreshKeywordButtons().then(r => console.log(r));
    });

    $('#moveBtn').click(function (event) {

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

    function autoGrow(el) {
        el.style.height = 'auto';        // reset so scrollHeight reflects content
        el.style.height = el.scrollHeight + 'px';
    }

    // Run on every textarea with that class, once layout is ready
    document.addEventListener('DOMContentLoaded', function () {
        document.querySelectorAll('textarea.keywordfont').forEach(function (el) {
            autoGrow(el);
            // Re-fit if the content ever changes
            el.addEventListener('input', function () { autoGrow(el); });
        });
    });

    // Also re-fit on window resize, since wrapping changes with width
    window.addEventListener('resize', function () {
        document.querySelectorAll('textarea.keywordfont').forEach(autoGrow);
    });

    // From https://gist.github.com/beiyuu/2029907
    $.fn.selectRange = function(start, end) {
        var e = document.getElementById($(this).attr('id')); // I don't know why... but $(this) don't want to work today :-/
        if (!e) return;
        else if (e.setSelectionRange) { e.focus(); e.setSelectionRange(start, end); } /* WebKit */
        else if (e.createTextRange) { var range = e.createTextRange(); range.collapse(true); range.moveEnd('character', end); range.moveStart('character', start); range.select(); } /* IE */
        else if (e.selectionStart) { e.selectionStart = start; e.selectionEnd = end; }
    };

    var t;

    function isSubset(subset, superset) {
        for (const item of subset) {
            if (!superset.has(item)) return false;
        }
        return true;
    }

    $('#vocabulary').on('input propertychange', function() {

        var self = this;
        clearTimeout(t);

        t = setTimeout(function() {

            var term = $.trim(self.value).toLowerCase();
            var autoComplete = "";
            var termsArray = term.split(',')
                .map(s => s.trim())
                .filter(Boolean);
            var finalTerm = termsArray[termsArray.length - 1];

            $("textarea.keywordfont").each(function() {

                var completion = $(this).val();
                const exp = '\\b' + finalTerm;
                const re = new RegExp(exp, "i");
                var match = finalTerm && re.test(completion);

                var keywordSet = new Set();
                var wordsSet = new Set();
                completion.split(',')
                    .map(s => s.trim())
                    .filter(Boolean)
                    .forEach(kw => keywordSet.add(kw));
                term.split(',')
                    .map(s => s.trim())
                    .filter(Boolean)
                    .forEach(kw => wordsSet.add(kw));

                const word = [...keywordSet].find(f => re.test(f));
                if (word !== undefined) {

                    wordsSet.delete(finalTerm);
                    wordsSet.add(word);

                    const subset = isSubset(wordsSet, keywordSet);
                    keywordSet.delete(word);

                    if (match && completion.length > 0) {
                        if (autoComplete === "") {

                            var remainingSet = keywordSet.difference(wordsSet);
                            autoComplete = Array.from(remainingSet).join(', ');
                            remnant = finalTerm.length < word.length ? word.slice(finalTerm.length - word.length) : "";
                            autoComplete = remnant + ", " + autoComplete;

                            $("textarea#vocabulary").val(term + autoComplete);
                            $("textarea#vocabulary").selectRange(term.length, term.length + autoComplete.length);
                        }
                        $(this).toggle(subset);
                    } else {
                        $(this).toggle(false);
                    }
                }
                else {
                    $(this).toggle(false);
                }
            });
        }, 150);
    });
});
