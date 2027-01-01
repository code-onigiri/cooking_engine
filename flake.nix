{
  description = "Cooking Engine — NeoForge 1.21.1";
  inputs.nixpkgs.url = "github:NixOS/nixpkgs/nixos-unstable";

  outputs = { nixpkgs, ... }:
    let
      pkgs = nixpkgs.legacyPackages.x86_64-linux;
      natives = pkgs.lib.makeLibraryPath (with pkgs; [
        libGL libx11 libxext libxi libxrandr libxrender libxcursor libxxf86vm
        libxinerama libxfixes libxcb libxkbcommon udev alsa-lib libpulseaudio flite
      ]);
    in {
      devShells.x86_64-linux.default = pkgs.mkShell {
        packages = [ pkgs.jdk21 ];
        JAVA_HOME = pkgs.jdk21.home;
        shellHook = ''
          export LD_LIBRARY_PATH="/run/opengl-driver/lib:${natives}''${LD_LIBRARY_PATH:+:$LD_LIBRARY_PATH}"
        '';
      };
    };
}
