require 'xcodeproj'

# Link native SDK products to the application. React Native itself still uses
# CocoaPods; the ad SDK and Google Mobile Ads are resolved by SPM.
module VeonPrebidSPM
  VEON_URL = 'https://github.com/veonadtech/prebid-ios-sdk.git'.freeze
  GOOGLE_URL = 'https://github.com/googleads/swift-package-manager-google-mobile-ads.git'.freeze

  def self.link(installer)
    # The native SDK is static. Link its products once, at the executable.
    # The bridge pod imports the modules through its Swift search paths.
    installer.aggregate_targets.each do |aggregate|
      aggregate.user_targets.each do |user_target|
        if user_target.product_type == 'com.apple.product-type.application'
          link_to_target(aggregate.user_project, user_target)
        elsif user_target.product_type == 'com.apple.product-type.bundle.unit-test'
          unlink_from_target(user_target)
        end
      end
    end
  end

  def self.unlink_from_target(target)
    products = target.package_product_dependencies.select do |item|
      [VEON_URL, GOOGLE_URL].include?(item.package&.repositoryURL)
    end
    target.frameworks_build_phase.files.to_a.each do |file|
      file.remove_from_project if products.include?(file.product_ref)
    end
    products.each(&:remove_from_project)
    target.build_configurations.each do |configuration|
      append_build_setting(configuration, 'SWIFT_INCLUDE_PATHS', '$(BUILT_PRODUCTS_DIR)')
      append_build_setting(configuration, 'FRAMEWORK_SEARCH_PATHS', '$(BUILT_PRODUCTS_DIR)')
    end
  end

  def self.append_build_setting(configuration, key, value)
    existing = Array(configuration.build_settings[key])
    existing.unshift('$(inherited)') unless existing.any? { |entry| entry.include?('$(inherited)') }
    existing << value unless existing.any? { |entry| entry.include?(value) }
    configuration.build_settings[key] = existing.join(' ')
  end

  def self.link_to_target(project, target)
    veon = package_reference(project, VEON_URL, '0.5.3')
    google = package_reference(project, GOOGLE_URL, '13.6.0')

    %w[
      VeonPrebidMobile
      VeonPrebidMobileGAMEventHandlers
      VeonPrebidMultiAdLoader
      VeonPrebidMultiAdLoaderGAM
      VeonPrebidMultiAdLoaderYandex
      VeonPrebidRemoteConfig
    ].each { |name| link_product(project, target, veon, name) }
    link_product(project, target, google, 'GoogleMobileAds')
  end

  def self.package_reference(project, url, version)
    reference = project.root_object.package_references.find { |item| item.repositoryURL == url }
    return reference if reference

    reference = project.new(Xcodeproj::Project::Object::XCRemoteSwiftPackageReference)
    reference.repositoryURL = url
    reference.requirement = { 'kind' => 'exactVersion', 'version' => version }
    project.root_object.package_references << reference
    reference
  end

  def self.link_product(project, target, package, name)
    return if target.package_product_dependencies.any? { |item| item.product_name == name }

    product = project.new(Xcodeproj::Project::Object::XCSwiftPackageProductDependency)
    product.package = package
    product.product_name = name
    target.package_product_dependencies << product

    build_file = project.new(Xcodeproj::Project::Object::PBXBuildFile)
    build_file.product_ref = product
    target.frameworks_build_phase.files << build_file
  end
end
