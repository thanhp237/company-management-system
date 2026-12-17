/*
 * Thêm/xoá dòng động cho form Inventra và đánh lại chỉ số name="prefix[i].field"
 * để Spring bind đúng vào List<...>.
 */
window.InventraRows = (function () {
    function renumber(tbody, prefix) {
        Array.from(tbody.rows).forEach(function (row, index) {
            row.querySelectorAll("[data-name], [name]").forEach(function (field) {
                var key = field.getAttribute("data-name");
                if (!key) {
                    var match = (field.getAttribute("name") || "").match(/\]\.(.+)$/);
                    if (!match) {
                        return;
                    }
                    key = match[1];
                    field.setAttribute("data-name", key);
                }
                field.setAttribute("name", prefix + "[" + index + "]." + key);
            });
        });
    }

    function bind(options) {
        var table = document.getElementById(options.table);
        var template = document.getElementById(options.template);
        var addButton = document.getElementById(options.addButton);
        if (!table || !template) {
            return;
        }
        var tbody = table.tBodies[0];
        renumber(tbody, options.prefix);

        if (addButton) {
            addButton.addEventListener("click", function () {
                tbody.appendChild(template.content.cloneNode(true));
                renumber(tbody, options.prefix);
                var last = tbody.rows[tbody.rows.length - 1];
                var first = last && last.querySelector("select, input");
                if (first) {
                    first.focus();
                }
                if (options.onAdd) {
                    options.onAdd(last);
                }
            });
        }

        tbody.addEventListener("click", function (event) {
            var button = event.target.closest("[data-remove-row]");
            if (!button) {
                return;
            }
            var row = button.closest("tr");
            if (row && !row.classList.contains("locked")) {
                row.remove();
                renumber(tbody, options.prefix);
            }
        });
    }

    return {bind: bind};
})();
