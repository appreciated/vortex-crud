// HugeRTE plugin: offers the placeholders of email templates in a toolbar menu and after typing {{
(function () {
    const rte = window.hugerte || window.tinymce;
    if (!rte || !rte.PluginManager) {
        return;
    }
    rte.PluginManager.add('placeholders', function (editor) {
        editor.options.register('placeholders', {
            processor: 'string[]',
            default: []
        });
        editor.options.register('placeholders_label', {
            processor: 'string',
            default: '{{ }}'
        });

        const placeholders = editor.options.get('placeholders') || [];
        const label = editor.options.get('placeholders_label') || '{{ }}';
        if (!placeholders.length) {
            return;
        }

        const menuItems = () => placeholders.map((token) => ({
            type: 'menuitem',
            text: token,
            onAction: () => editor.insertContent(token)
        }));

        editor.ui.registry.addMenuButton('placeholders', {
            text: label,
            tooltip: label,
            fetch: (callback) => callback(menuItems())
        });

        editor.ui.registry.addAutocompleter('placeholders', {
            trigger: '{{',
            minChars: 0,
            columns: 1,
            fetch: (pattern) => {
                const query = pattern.toLowerCase();
                const matched = placeholders
                    .filter((token) => token.toLowerCase().includes(query))
                    .map((token) => ({
                        type: 'autocompleteitem',
                        value: token,
                        text: token
                    }));
                return Promise.resolve(matched);
            },
            onAction: (api, rng, value) => {
                editor.selection.setRng(rng);
                editor.insertContent(value);
                api.hide();
            }
        });
    });
})();
