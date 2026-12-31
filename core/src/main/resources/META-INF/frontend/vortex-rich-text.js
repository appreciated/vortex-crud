// The text of an editor lives in a separate document, which has to be told whether the page is light or dark.
import './hugerte-loader.js';

const syncColorScheme = () => document.querySelectorAll('vaadin-huge-rte .tox-edit-area__iframe').forEach(frame => {
    const text = frame.contentDocument?.documentElement;
    if (text) text.style.colorScheme = getComputedStyle(frame).colorScheme;
});

window.hugerte.on('AddEditor', ({editor}) => editor.on('init', syncColorScheme));
new MutationObserver(syncColorScheme).observe(document.documentElement, {attributes: true});
