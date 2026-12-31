// The link still opens the recording in browsers without native dialogs.
const dialog = document.querySelector('#demo');
const trigger = document.querySelector('#watch-demo');
const clip = dialog.querySelector('video');

if (dialog.showModal) {
  trigger.setAttribute('aria-haspopup', 'dialog');
  trigger.addEventListener('click', event => {
    if (event.ctrlKey || event.metaKey || event.shiftKey || event.altKey || event.button) return;
    event.preventDefault();
    dialog.showModal();
    if (!clip.src) clip.src = trigger.href;
    else clip.currentTime = 0;
    // Browsers that decline playback leave the native play button available.
    clip.play().catch(() => {
      if (clip.error) document.querySelector('#fallback').hidden = false;
    });
  });
  dialog.querySelector('button').addEventListener('click', () => dialog.close());
  dialog.addEventListener('click', event => {
    if (event.target !== dialog) return;
    const area = dialog.getBoundingClientRect();
    if (event.clientX < area.left || event.clientX > area.right ||
        event.clientY < area.top || event.clientY > area.bottom) dialog.close();
  });
  dialog.addEventListener('close', () => clip.pause());
  window.addEventListener('pagehide', () => clip.pause());
}

// Restore the relevant instructions even if a visitor already explored other options.
document.querySelector('#stream-guide').addEventListener('click', () => {
  document.querySelector('#online').checked = true;
});
// Closing the previous phone preview can move the selected row above the viewport.
const masthead = document.querySelector('.masthead');
document.querySelector('.choices').addEventListener('change', event => {
  const row = event.target.parentElement;
  requestAnimationFrame(() => {
    const { top, bottom } = row.getBoundingClientRect();
    if (top < masthead.getBoundingClientRect().bottom || bottom > innerHeight) {
      row.scrollIntoView({ block: row.offsetHeight > innerHeight / 2 ? 'start' : 'nearest', behavior: 'instant' });
    }
  });
});

const install = document.querySelector('#install');
document.querySelector('a[href="#install"]').addEventListener('click', () => { install.open = true; });
if (location.hash === '#install') install.open = true;
