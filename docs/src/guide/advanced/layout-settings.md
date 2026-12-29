# Component pages for server owners

Since 7.15.0, [component pages](./layout-pages) use the same optional pack as [dialog panels](./ui-service#dialog-panel). The API is experimental and may change. Eligible Java Edition 26.3 players can decline and use plain dialogs. UltiTools does not kick them.

In tests on the vanilla Java Edition 26.3 client, the game used about 175 MB more memory after loading the panel pack. We measured the increase in used heap plus committed off-heap memory after garbage collection, excluding some GPU memory. Task Manager shows a larger increase in process memory because Java holds additional memory in reserve. The amount varies with the client’s memory settings.

## Pack upgrades

The default `github` mode and `"off"` need no changes. For a custom mirror, serve the exact `ultitools-dialog-panel-2.zip` for the installed build. For a merged pack, replace the complete `assets/ultitools` tree including license notices. A missing or damaged texture can remove all graphics in every font referencing it.

## Image downloads

After the panel pack loads, the client may receive one more optional request and reload resources again. Clients connect directly to sites chosen by module and plugin authors. The combined limit is 8 packs and 16,000,000 bytes. Owners are sorted by case-sensitive name without the prefix. Only ties use the full key. Merged sources use neither slots nor download bytes.

In UltiTools’ `config.yml`, use the exact keys from the log. This example blocks one module, uses a merged plugin pack and disables animation. Leave the Boolean unquoted.

~~~yaml
dialog-panel:
  mode: "github"
  animations: false
  images:
    disabled: ["module:Star Bay"]
    merged: ["plugin:Harbor"]
~~~

Copy each generated `assets/uti_…` directory into your pack before listing its owner under `merged`. Global `mode: "merged"` sends nothing. Include the panel tree too and list every merged owner. Disabled takes precedence. Unknown keys produce warnings and leave the intended source unchanged. Invalid lists disable all images. Run `/ul reload` and reconnect for new downloads.

## Failed downloads

A missing image leaves a placeholder. Reconnect to retry. Failures from three distinct players without an intervening success pause that source until restart or a source change. Repeated failures by one player count once.

One failed download can discard all pending packs, including another plugin’s. Loaded packs remain active. If its own batch reports a failure, UltiTools retries the discarded companions once. If only another plugin fails, discarded images wait for reconnect. Stagger requests or merge the packs.

## Page size

Above 160 KiB of component JSON the server warns once per owner. Above 256 KiB or when the page cannot be rendered safely, the session switches to plain dialogs. Reduce the number of components or split the page. A component that exceeds the available dimensions still causes a layout error.
