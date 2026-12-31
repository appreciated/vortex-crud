// HugeRTE plugin: keeps the content on one line and without formatting
hugerte.PluginManager.add('single_line', (editor) => {
    const blocked = ['bold', 'italic', 'underline', 'formatblock', 'mcetoggleformat'];
    editor.on('keydown', (event) => {
        if (event.key === 'Enter') {
            event.preventDefault();
        }
    });
    editor.on('BeforeExecCommand', (event) => {
        if (blocked.includes(event.command.toLowerCase())) {
            event.preventDefault();
        }
    });
    editor.on('PastePreProcess', (event) => {
        event.content = event.content.replace(/<\/p>\s*<p>|<br\s*\/?>|\r?\n/g, ' ');
    });
});
