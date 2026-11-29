// Dokka's navigation opens and closes its parts with inline onclick handlers, which the site's
// CSP doesn't run. The build (scripts/postbuild.ts) turns each into data-toc-part="<part>", and
// this calls Dokka's own handler for it, as the onclick did.
document.addEventListener("click", (event) => {
  const button = event.target instanceof Element ? event.target.closest("button[data-toc-part]") : null;
  if (button && typeof window.handleTocButtonClick === "function") window.handleTocButtonClick(event, button.getAttribute("data-toc-part"));
});
